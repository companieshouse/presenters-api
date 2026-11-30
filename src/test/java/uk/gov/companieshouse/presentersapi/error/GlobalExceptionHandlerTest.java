package uk.gov.companieshouse.presentersapi.error;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import uk.gov.companieshouse.logging.Logger;
import uk.gov.companieshouse.presentersapi.exception.InternalServerError;
import uk.gov.companieshouse.presentersapi.exception.PresenterNotFoundException;
import uk.gov.companieshouse.presentersapi.exception.PresenterTypeNotFoundException;
import uk.gov.companieshouse.presentersapi.exception.PresenterTypeNotValidException;
import uk.gov.companieshouse.presentersapi.exception.PresenterValidationException;

@ExtendWith(MockitoExtension.class)
@DisplayName("GlobalExceptionHandler tests")
class GlobalExceptionHandlerTest {

    @Mock
    private Logger logger;

    private GlobalExceptionHandler handler;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler(logger);
    }

    @Test
    @DisplayName("should handle unprocessable entity exceptions")
    void shouldHandleUnprocessableEntityExceptions() {
        ApiErrors result = handler.handleUnprocessableEntityException(
            new PresenterTypeNotValidException("invalid presenter type"),
            webRequest("/presenters/validate"));

        assertNotNull(result);
        assertEquals(1, result.getErrorCount());
        verify(logger, times(1)).error(anyString(), any(Exception.class), anyMap());
    }

    @Test
    @DisplayName("should return HTTP 422 for business rule exceptions")
    void shouldReturnUnprocessableEntityForBusinessRuleExceptions() throws NoSuchMethodException {
        final var responseStatus = GlobalExceptionHandler.class
            .getMethod("handleUnprocessableEntityException", Exception.class, WebRequest.class)
            .getAnnotation(ResponseStatus.class);

        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT, responseStatus.value());
    }

    @Test
    @DisplayName("should retain HTTP 400 for presenter validation exceptions")
    void shouldRetainBadRequestForPresenterValidationExceptions() throws NoSuchMethodException {
        final var responseStatus = GlobalExceptionHandler.class
            .getMethod("handleBadRequestException", Exception.class, WebRequest.class)
            .getAnnotation(ResponseStatus.class);

        assertEquals(HttpStatus.BAD_REQUEST, responseStatus.value());
        assertNotNull(handler.handleBadRequestException(
            new PresenterValidationException("invalid presenter details"),
            webRequest("/presenters/validate")));
    }

    @Test
    @DisplayName("should handle presenter type not found exceptions as bad requests")
    void shouldHandlePresenterTypeNotFoundExceptionsAsBadRequests() throws NoSuchMethodException {
        final var badRequestHandler = GlobalExceptionHandler.class
            .getMethod("handleBadRequestException", Exception.class, WebRequest.class)
            .getAnnotation(ExceptionHandler.class);
        final var notFoundHandler = GlobalExceptionHandler.class
            .getMethod("handleNotFoundException", Exception.class, WebRequest.class)
            .getAnnotation(ExceptionHandler.class);

        assertTrue(Arrays.asList(badRequestHandler.value()).contains(PresenterTypeNotFoundException.class));
        assertFalse(Arrays.asList(notFoundHandler.value()).contains(PresenterTypeNotFoundException.class));

        final ApiErrors result = handler.handleBadRequestException(
            new PresenterTypeNotFoundException("presenter type not found"),
            webRequest("/presenters/type"));

        assertNotNull(result);
        assertEquals(1, result.getErrorCount());
        verify(logger, times(1)).error(anyString(), any(Exception.class), anyMap());
    }

    @Test
    @DisplayName("should handle not found exceptions")
    void shouldHandleNotFoundExceptions() {
        ApiErrors result = handler.handleNotFoundException(
            new PresenterNotFoundException("presenter not found"),
            webRequest("/presenters/not-found"));

        assertNotNull(result);
        assertEquals(1, result.getErrorCount());
        verify(logger, times(1)).error(anyString(), any(Exception.class), anyMap());
    }

    @Test
    @DisplayName("should handle internal server error exception")
    void shouldHandleInternalServerErrorException() {
        ApiErrors result = handler.handleAllUncaughtException(
            new InternalServerError("boom"),
            webRequest("/presenters/internal"));

        assertNotNull(result);
        assertEquals(1, result.getErrorCount());
        verify(logger, times(1)).error(anyString(), any(Exception.class), anyMap());
    }

    private ServletWebRequest webRequest(final String uri) {
        return new ServletWebRequest(new MockHttpServletRequest("GET", uri));
    }
}