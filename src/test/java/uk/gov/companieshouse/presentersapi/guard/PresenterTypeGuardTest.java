package uk.gov.companieshouse.presentersapi.guard;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import uk.gov.companieshouse.presentersapi.data.enums.PresenterType;
import uk.gov.companieshouse.service.rest.err.Err;

class PresenterTypeGuardTest {

    @ParameterizedTest
    @EnumSource(PresenterType.class)
    void shouldResolveKnownPresenterType(final PresenterType presenterType) {
        final var result = new PresenterTypeGuard().fromQuery(presenterType.code());

        assertThat(result.hasPassed(), is(true));
        assertThat(result.value(), is(presenterType));
        assertThat(result.errors(), is(List.of()));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "  "})
    void shouldReportRequiredPresenterTypeWhenNullOrBlank(final String code) {
        final var result = new PresenterTypeGuard().fromQuery(code);

        assertThat(result.hasFailed(), is(true));
        assertThat(result.errors().size(), is(1));
        final var error = result.errors().getFirst();
        assertThat(error.getLocation(), is("presenter_type"));
        assertThat(error.getLocationType(), is(Err.LOCATION_TYPE_QUERY));
        assertThat(error.getType(), is(Err.ERR_TYPE_VALIDATION));
        assertThat(error.getError(), is("Presenter type is required"));
        assertThat(error.getErrorValues(), is(Map.of()));
    }

    @Test
    void shouldReportInvalidPresenterTypeAtQueryParameter() {
        final var result = new PresenterTypeGuard().fromQuery("unknown-presenter");

        assertThat(result.hasFailed(), is(true));
        assertThat(result.errors().size(), is(1));
        final var error = result.errors().getFirst();
        assertThat(error.getLocation(), is("presenter_type"));
        assertThat(error.getLocationType(), is(Err.LOCATION_TYPE_QUERY));
        assertThat(error.getType(), is(Err.ERR_TYPE_VALIDATION));
        assertThat(error.getError(), is("Presenter type is invalid"));
        assertThat(error.getErrorValues(), is(Map.of("rejected", "unknown-presenter")));
    }
}
