package uk.gov.companieshouse.presentersapi.config;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.hamcrest.MatcherAssert.assertThat;

import io.micrometer.registry.otlp.OtlpMeterRegistry;
import io.opentelemetry.sdk.logs.SdkLoggerProvider;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.StandardEnvironment;

/**
 * Starts a real SpringApplication against the packaged application.properties so that placeholder resolution and
 * auto-configuration are exercised, which ApplicationContextRunner does not do.
 *
 * <p>Spring Boot's own mapping of OTEL_EXPORTER_OTLP_ENDPOINT to the per-signal endpoints reads the real process
 * environment, which a test cannot set. It is therefore disabled here so host OTEL_* variables cannot affect the
 * result, and the endpoints it would produce are supplied as properties instead.
 */
class OpenTelemetryApplicationPropertiesTest {

    private static final String COLLECTOR = "http://collector:4318";
    private static final String LOGS_ENDPOINT = "management.opentelemetry.logging.export.otlp.endpoint";
    private static final String TRACES_ENDPOINT = "management.opentelemetry.tracing.export.otlp.endpoint";
    private static final String METRICS_URL = "management.otlp.metrics.export.url";

    @Configuration
    @EnableAutoConfiguration
    static class MinimalApplication {
    }

    @Test
    void shouldStartWithoutExportersWhenTelemetryIsDisabledAndEndpointIsAbsent() {
        run(Map.of(), Map.of(), context -> {
            final var environment = context.getEnvironment();

            assertThat(environment.getProperty("management.opentelemetry.enabled"), is("false"));
            assertThat(environment.getProperty("management.otlp.metrics.export.enabled"), is("false"));
            assertThat(environment.getProperty(LOGS_ENDPOINT), is(nullValue()));
            assertThat(environment.getProperty(TRACES_ENDPOINT), is(nullValue()));
            assertThat(environment.getProperty(METRICS_URL), is(nullValue()));
            assertThat("No metrics should be exported while telemetry is disabled",
                context.getBeansOfType(OtlpMeterRegistry.class).size(), is(0));
            assertThat("No tracer provider should exist while telemetry is disabled",
                context.getBeansOfType(SdkTracerProvider.class).size(), is(0));
            assertThat("No logger provider should exist while telemetry is disabled",
                context.getBeansOfType(SdkLoggerProvider.class).size(), is(0));
        });
    }

    @Test
    void shouldExportAllSignalsWhenTelemetryIsEnabled() {
        run(Map.of("OTEL_LOG_ENABLED", "true"), endpoints(), context -> {
            final var environment = context.getEnvironment();

            assertThat(environment.getProperty("management.opentelemetry.enabled"), is("true"));
            assertThat(environment.getProperty("management.otlp.metrics.export.enabled"), is("true"));
            assertThat(environment.getProperty(METRICS_URL), is(COLLECTOR + "/v1/metrics"));
            assertThat("Metrics should be exported when telemetry is enabled",
                context.getBeansOfType(OtlpMeterRegistry.class).size(), is(1));
            assertThat(context.getBeansOfType(SdkTracerProvider.class).size(), is(1));
            assertThat(context.getBeansOfType(SdkLoggerProvider.class).size(), is(1));
        });
    }

    @Test
    void shouldNotExportMetricsWhenEndpointIsPresentButTelemetryIsDisabled() {
        run(Map.of(), endpoints(), context -> {
            assertThat(context.getEnvironment().getProperty("management.opentelemetry.enabled"), is("false"));
            assertThat("Metrics export must follow the telemetry switch, not the endpoint",
                context.getBeansOfType(OtlpMeterRegistry.class).size(), is(0));
            assertThat(context.getBeansOfType(SdkTracerProvider.class).size(), is(0));
            assertThat(context.getBeansOfType(SdkLoggerProvider.class).size(), is(0));
        });
    }

    @Test
    void shouldUseSamplerArgumentWhenProvided() {
        run(Map.of("OTEL_TRACES_SAMPLER_ARG", "0.5"), Map.of(), context ->
            assertThat(context.getEnvironment().getProperty("management.tracing.sampling.probability"), is("0.5")));
    }

    @Test
    void shouldDefaultSamplingProbabilityWhenSamplerArgumentIsAbsent() {
        run(Map.of(), Map.of(), context ->
            assertThat(context.getEnvironment().getProperty("management.tracing.sampling.probability"), is("0.1")));
    }

    private static Map<String, String> endpoints() {
        return Map.of(
            LOGS_ENDPOINT, COLLECTOR + "/v1/logs",
            TRACES_ENDPOINT, COLLECTOR + "/v1/traces",
            METRICS_URL, COLLECTOR + "/v1/metrics");
    }

    // Replaces the environment seen by placeholders, so OTEL_* variables on the host cannot leak into the test.
    private static void run(final Map<String, String> environmentVariables, final Map<String, String> properties,
        final Consumer<ConfigurableApplicationContext> assertions) {
        final var arguments = new ArrayList<String>();
        arguments.add("--spring.main.banner-mode=off");
        arguments.add("--spring.config.location=" + packagedApplicationProperties());
        arguments.add("--management.opentelemetry.map-environment-variables=false");
        properties.forEach((key, value) -> arguments.add("--" + key + "=" + value));

        try (final var context = new SpringApplicationBuilder(MinimalApplication.class)
            .web(WebApplicationType.NONE)
            .environment(environmentWith(environmentVariables))
            .run(arguments.toArray(String[]::new))) {
            assertions.accept(context);
        }
    }

    // src/test/resources/application.properties shadows the packaged file on the classpath, so load it by path.
    private static String packagedApplicationProperties() {
        try {
            final var classesDirectory = Path.of(
                OpenTelemetryHttpObservationConfig.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            return classesDirectory.resolve("application.properties").toUri().toString();
        } catch (final URISyntaxException e) {
            throw new IllegalStateException("Unable to locate packaged application.properties", e);
        }
    }

    private static ConfigurableEnvironment environmentWith(final Map<String, String> variables) {
        final Map<String, Object> systemEnvironment = new HashMap<>(variables);
        return new StandardEnvironment() {
            @Override
            public Map<String, Object> getSystemEnvironment() {
                return systemEnvironment;
            }
        };
    }
}
