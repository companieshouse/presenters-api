package uk.gov.companieshouse.presentersapi.config;

import io.micrometer.common.KeyValue;
import io.micrometer.common.KeyValues;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.observation.OpenTelemetryServerRequestObservationConvention;
import org.springframework.http.server.observation.ServerRequestObservationContext;
import org.springframework.http.server.observation.ServerRequestObservationConvention;

@Configuration
public class OpenTelemetryHttpObservationConfig {

    // Emits OpenTelemetry HTTP semantic convention attributes (http.request.method,
    // http.response.status_code, http.route) instead of Micrometer's method/status/uri keys,
    // which X-Ray does not map.
    @Bean
    ServerRequestObservationConvention serverRequestObservationConvention() {
        return new UrlAwareConvention();
    }

    // The standard convention only emits url.path and url.scheme, so X-Ray cannot build the URL.
    static class UrlAwareConvention extends OpenTelemetryServerRequestObservationConvention {

        @Override
        public KeyValues getHighCardinalityKeyValues(final ServerRequestObservationContext context) {
            final var request = context.getCarrier();
            final var keyValues = super.getHighCardinalityKeyValues(context);

            if (request == null || request.getRequestURL() == null) {
                return keyValues;
            }

            final var url = request.getRequestURL().toString();
            final var query = request.getQueryString();

            return keyValues.and(KeyValue.of("url.full", query == null ? url : url + "?" + query));
        }
    }
}
