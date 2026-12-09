package uk.gov.companieshouse.presentersapi.error;

import jakarta.validation.ConstraintViolationException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import uk.gov.companieshouse.presentersapi.controller.ExemptUserControllerImpl;
import uk.gov.companieshouse.presentersapi.exception.ExemptUserNotFoundException;
import uk.gov.companieshouse.presentersapi.guard.ErrorLocation;
import uk.gov.companieshouse.presentersapi.guard.GuardErrors;
import uk.gov.companieshouse.service.ServiceResult;
import uk.gov.companieshouse.service.rest.err.Errors;
import uk.gov.companieshouse.service.rest.response.ChResponseBody;
import uk.gov.companieshouse.service.rest.response.PluggableResponseEntityFactory;

@RestControllerAdvice(assignableTypes = ExemptUserControllerImpl.class)
@ConditionalOnProperty(prefix = "feature", name = "endpoints-enabled", havingValue = "true")
public class ExemptUserValidationHandler {

	private final PluggableResponseEntityFactory responseEntityFactory;

	public ExemptUserValidationHandler(final PluggableResponseEntityFactory responseEntityFactory) {
		this.responseEntityFactory = responseEntityFactory;
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<ChResponseBody<Object>> handleInvalidOrMissingEmail(final ConstraintViolationException ex) {

		final var errors = new Errors();

		if (ex.getMessage().equals("getExemptUserDetails.arg0: must be a well-formed email address")) {

			errors.addError(GuardErrors.invalid(
				ErrorLocation.QUERY, "email", "Email is invalid"));

			return responseEntityFactory.createResponse(ServiceResult.invalid(errors));
		} else if (ex.getMessage().equals("getExemptUserDetails.arg0: size must be between 1 and 2147483647")) {

			errors.addError(GuardErrors.invalid(
				ErrorLocation.QUERY,"email", "Email is required"));

			return responseEntityFactory.createResponse(ServiceResult.invalid(errors));
		} else {

			errors.addError(GuardErrors.invalid(ErrorLocation.QUERY, "email", "Email is invalid"));

			return responseEntityFactory.createResponse(ServiceResult.invalid(errors));
		}
	}

	@ExceptionHandler(ExemptUserNotFoundException.class)
	public ResponseEntity<ChResponseBody<Object>> handleExemptUserNotFound(final ExemptUserNotFoundException ex) {

		final var errors = new Errors();

		errors.addError(GuardErrors.invalid(ErrorLocation.QUERY,"email", "No exempt user details found"));

		final ChResponseBody<Object> responseBody = ChResponseBody.createErrorsBody(errors);

		return ResponseEntity.status(HttpStatus.NOT_FOUND)
			.cacheControl(CacheControl.noStore())
			.body(responseBody);
	}
}
