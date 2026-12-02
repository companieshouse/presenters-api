package uk.gov.companieshouse.presentersapi.config;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.instrumentation.logback.appender.v1_0.OpenTelemetryAppender;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class OpenTelemetryAppenderInitializerTest {

    private static final String ENABLED_PROPERTY = "management.opentelemetry.enabled";

    private final OpenTelemetry openTelemetry = OpenTelemetry.noop();

    // Registers the real component so its @ConditionalOnProperty is evaluated by Spring.
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
        .withUserConfiguration(OpenTelemetryAppenderInitializer.class)
        .withBean(OpenTelemetry.class, () -> openTelemetry);

    @Test
    void shouldInstallOpenTelemetryAppenderWhenInitialised() {
        try (final var appender = mockStatic(OpenTelemetryAppender.class)) {
            new OpenTelemetryAppenderInitializer(openTelemetry).afterPropertiesSet();

            appender.verify(() -> OpenTelemetryAppender.install(openTelemetry));
        }
    }

    @Test
    void shouldCreateInitializerAndInstallAppenderWhenOpenTelemetryIsEnabled() {
        try (final var appender = mockStatic(OpenTelemetryAppender.class)) {
            contextRunner
                .withPropertyValues(ENABLED_PROPERTY + "=true")
                .run(context -> {
                    assertThat("Initialiser should be registered when OpenTelemetry is enabled",
                        context.getBeansOfType(OpenTelemetryAppenderInitializer.class).size(), is(1));
                    appender.verify(() -> OpenTelemetryAppender.install(openTelemetry));
                });
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"false", "", "yes"})
    void shouldNotCreateInitializerOrInstallAppenderWhenOpenTelemetryIsNotEnabled(final String value) {
        try (final var appender = mockStatic(OpenTelemetryAppender.class)) {
            contextRunner
                .withPropertyValues(ENABLED_PROPERTY + "=" + value)
                .run(context -> {
                    assertThat("Initialiser should not be registered when OpenTelemetry is not enabled",
                        context.getBeansOfType(OpenTelemetryAppenderInitializer.class).isEmpty(), is(true));
                    appender.verify(() -> OpenTelemetryAppender.install(any(OpenTelemetry.class)), never());
                });
        }
    }

    @Test
    void shouldNotCreateInitializerOrInstallAppenderWhenOpenTelemetryPropertyIsMissing() {
        try (final var appender = mockStatic(OpenTelemetryAppender.class)) {
            contextRunner.run(context -> {
                assertThat("Initialiser should not be registered when OpenTelemetry property is absent",
                    context.getBeansOfType(OpenTelemetryAppenderInitializer.class).isEmpty(), is(true));
                appender.verify(() -> OpenTelemetryAppender.install(any(OpenTelemetry.class)), never());
            });
        }
    }
}
