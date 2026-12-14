package uk.gov.companieshouse.presentersapi.error;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.mockito.Mockito.*;

import java.lang.annotation.Annotation;
import java.util.Set;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.metadata.ConstraintDescriptor;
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
        "email, 'Email is invalid'",
        "notNull, 'Email is invalid'",
        "size, 'Email is required'"
    })
    void shouldReturnBadRequestWithExpectedErrorWhenEmailValidationFails(
           final String constraint, final String expectedMessage) {
        final var exception = new ConstraintViolationException(
            Set.of(createViolation(constraintAnnotation(constraint))));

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
    private Annotation constraintAnnotation(final String constraint) {
        return switch (constraint) {
            case "email" -> mock(Email.class);
            case "size" -> {
                final Size annotation = mock(Size.class);
                when(annotation.min()).thenReturn(1);
                yield annotation;
            }
            default -> mock(NotNull.class);
        };
    }
    private ConstraintViolation<Object> createViolation(final Annotation annotation) {
        final ConstraintDescriptor<Annotation> descriptor = mock(ConstraintDescriptor.class);
        when(descriptor.getAnnotation()).thenReturn(annotation);
        final ConstraintViolation<Object> violation = mock(ConstraintViolation.class);
        doReturn(descriptor).when(violation).getConstraintDescriptor();
        return violation;
    }

}
