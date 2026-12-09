package uk.gov.companieshouse.presentersapi.error;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.hamcrest.MatcherAssert.assertThat;

import java.util.Set;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import uk.gov.companieshouse.presentersapi.config.ResponseEntityFactoryConfig;
import uk.gov.companieshouse.presentersapi.exception.ExemptUserNotFoundException;
import uk.gov.companieshouse.presentersapi.guard.ErrorLocation;
import uk.gov.companieshouse.presentersapi.guard.GuardErrors;

class ExemptUserValidationHandlerTest {

    private final ExemptUserValidationHandler handler =
        new ExemptUserValidationHandler(
            new ResponseEntityFactoryConfig().createResponseFactory());

    @ParameterizedTest
    @CsvSource({
        "'getExemptUserDetails.arg0: must be a well-formed email address', 'Email is invalid'",
        "'getExemptUserDetails.arg0: size must be between 1 and 2147483647', 'Email is required'",
        "'Unexpected validation message', 'Email is invalid'"
    })
    void shouldReturnBadRequestWithExpectedErrorWhenEmailValidationFails(
            final String exceptionMessage,
            final String expectedMessage) {
        final var exception = new ConstraintViolationException(
            exceptionMessage, Set.of());

        final var response = handler.handleInvalidOrMissingEmail(exception);

        assertThat(response.getStatusCode(), is(HttpStatus.BAD_REQUEST));
        assertThat(response.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL),
            is("no-store"));
        assertThat(response.getBody(), is(notNullValue()));

        final var errors = response.getBody().getErrorBody();
        assertThat(errors, is(notNullValue()));
        assertThat(errors.size(), is(1));
        assertThat(errors.containsError(GuardErrors.invalid(
            ErrorLocation.QUERY, "email", expectedMessage)), is(true));
    }

    @Test
    void shouldReturnNotFoundWithErrorBodyWhenExemptUserDoesNotExist() {
        final var exception =
            new ExemptUserNotFoundException("No exempt user details found");

        final var response = handler.handleExemptUserNotFound(exception);

        assertThat(response.getStatusCode(), is(HttpStatus.NOT_FOUND));
        assertThat(response.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL),
            is("no-store"));
        assertThat(response.getBody(), is(notNullValue()));

        final var errors = response.getBody().getErrorBody();
        assertThat(errors, is(notNullValue()));
        assertThat(errors.size(), is(1));
        assertThat(errors.containsError(GuardErrors.invalid(
            ErrorLocation.QUERY, "email", "No exempt user details found")),
            is(true));
    }
}
