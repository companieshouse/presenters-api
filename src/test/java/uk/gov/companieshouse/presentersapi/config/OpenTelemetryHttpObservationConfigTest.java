package uk.gov.companieshouse.presentersapi.config;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;

import java.util.Optional;

import io.micrometer.common.KeyValue;
import io.micrometer.common.KeyValues;
import org.junit.jupiter.api.Test;
import org.springframework.http.server.observation.ServerRequestObservationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class OpenTelemetryHttpObservationConfigTest {

    @Test
    void shouldEmitOpenTelemetryHttpAttributesWhenRequestIsObserved() {
        final var convention = new OpenTelemetryHttpObservationConfig().serverRequestObservationConvention();
        final var response = new MockHttpServletResponse();
        response.setStatus(200);
        final var request = new MockHttpServletRequest("GET", "/presenters/presenter-types");
        request.setQueryString("form_type=AD01");
        final var context = new ServerRequestObservationContext(request, response);
        context.setPathPattern("/presenters/presenter-types");

        final var lowCardinalityKeyValues = convention.getLowCardinalityKeyValues(context);
        final var highCardinalityKeyValues = convention.getHighCardinalityKeyValues(context);

        assertThat(value(lowCardinalityKeyValues, "http.request.method"), is(Optional.of("GET")));
        assertThat(value(lowCardinalityKeyValues, "http.response.status_code"), is(Optional.of("200")));
        assertThat(value(lowCardinalityKeyValues, "http.route"), is(Optional.of("/presenters/presenter-types")));
        assertThat(
                value(highCardinalityKeyValues, "url.full"),
                is(Optional.of("http://localhost/presenters/presenter-types?form_type=AD01")));
    }

    private Optional<String> value(final KeyValues keyValues, final String key) {
        return keyValues
                   .stream()
                   .filter(keyValue -> keyValue.getKey().equals(key))
                   .map(KeyValue::getValue)
                   .findFirst();
    }
}
