package uk.gov.companieshouse.presentersapi.controller;

import jakarta.validation.Valid;
import java.util.Set;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import uk.gov.companieshouse.api.presenters.api.PresenterValidationRequestApi;
import uk.gov.companieshouse.api.presenters.model.ValidationRequest;
import uk.gov.companieshouse.api.presenters.model.ValidationResponse;
import uk.gov.companieshouse.presentersapi.annotation.FeatureFlag;
import uk.gov.companieshouse.presentersapi.guard.FormTypeGuard;
import uk.gov.companieshouse.presentersapi.guard.Guarded;
import uk.gov.companieshouse.presentersapi.guard.RequestListGuard;
import uk.gov.companieshouse.presentersapi.service.PresenterValidationService;
import uk.gov.companieshouse.service.ServiceResult;
import uk.gov.companieshouse.service.rest.err.Errors;
import uk.gov.companieshouse.service.rest.response.ChResponseBody;
import uk.gov.companieshouse.service.rest.response.PluggableResponseEntityFactory;

/**
 * REST controller for evaluating presenter business rules against submitted form details.
 *
 * <p>Request fields are checked by guards before the business-rule check is performed, delegated to {@link PresenterValidationService}. Guard errors are
 * combined into one response; otherwise, the service result is mapped to an HTTP response.
 *
 * <p>HTTP status semantics:
 * <ul>
 *     <li>{@code 200}: presenter details are recognised, complete and pass business rules.</li>
 *     <li>{@code 422}: presenter details are recognised and complete but fail business rules.</li>
 *     <li>{@code 400}: presenter details are not recognised, incomplete or duplicated.</li>
 * </ul>
 */
@RestController
@FeatureFlag("endpoints-enabled")
public class PresenterValidationControllerImpl implements PresenterValidationRequestApi {

    private static final Set<String> GUARDED_REQUIRED_FIELDS = Set.of("formType", "statementIds", "dataTypes");

    private final PresenterValidationService presenterValidationService;
    private final PluggableResponseEntityFactory responseEntityFactory;
    private final FormTypeGuard formTypeGuard;

    public PresenterValidationControllerImpl(final PresenterValidationService presenterValidationService,
        final PluggableResponseEntityFactory responseEntityFactory, final FormTypeGuard formTypeGuard) {
        this.presenterValidationService = presenterValidationService;
        this.responseEntityFactory = responseEntityFactory;
        this.formTypeGuard = formTypeGuard;
    }

    /**
     * Guards the form type, statement identifiers and data object types in the request, then evaluates the
     * presenter business rules.
     *
     * @param validationRequest request containing the form type, statement identifiers and data object types
     * @return an HTTP response containing the business-rule result or the combined request-guard errors
     */
    @Override
    public ResponseEntity<ChResponseBody<ValidationResponse>> validatePresenterDetails(@Valid final ValidationRequest validationRequest) {

        final var errors = guardForBadRequest(validationRequest);

        if (errors.hasErrors()) {
            return responseEntityFactory.createResponse(ServiceResult.invalid(errors));
        }

        final var validationResult = presenterValidationService.validatePresenterDetails(validationRequest);

        return responseEntityFactory.createResponse(validationResult);
    }

    /**
     * Handles required-field validation raised by Spring before the controller's guards run. Reuses all
     * guards to return their combined errors in the usual response shape; unrelated validation failures
     * are rethrown for Spring's normal handling.
     *
     * <p>This method must remain public: Spring method validation can create a CGLIB proxy for the generated API
     * interface, and a private handler would execute on the proxy without access to the injected guard.
     *
     * @param exception the request validation failure
     * @return the combined guard errors
     * @throws MethodArgumentNotValidException if the validation failure is not handled by the guards
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ChResponseBody<ValidationResponse>> handleInvalidRequest(
        final MethodArgumentNotValidException exception) throws MethodArgumentNotValidException {
        final var bindingResult = exception.getBindingResult();
        if (!bindingResult.hasErrors()
            || !(bindingResult.getTarget() instanceof ValidationRequest request)
            || !bindingResult.getAllErrors().stream().allMatch(error -> error instanceof final FieldError fieldError
                && "NotNull".equals(fieldError.getCode())
                && GUARDED_REQUIRED_FIELDS.contains(fieldError.getField())
                && fieldError.getRejectedValue() == null)) {
            throw exception;
        }

        return responseEntityFactory.createResponse(ServiceResult.invalid(guardForBadRequest(request)));
    }

    private Errors guardForBadRequest(final ValidationRequest request) {
        final var formType = formTypeGuard.fromBody(request.getFormType());
        final var statements = RequestListGuard.guardStatements(request.getStatementIds());
        final var dataTypes = RequestListGuard.guardDataObjectTypes(request.getDataTypes());

        return Guarded.combinedErrors(formType, statements, dataTypes);
    }

}
