package uk.gov.companieshouse.presentersapi.controller;

import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import uk.gov.companieshouse.api.presenters.api.PresenterValidationRequestApi;
import uk.gov.companieshouse.api.presenters.model.ValidationRequest;
import uk.gov.companieshouse.api.presenters.model.ValidationResponse;
import uk.gov.companieshouse.presentersapi.guard.FormTypeGuard;
import uk.gov.companieshouse.presentersapi.guard.Guarded;
import uk.gov.companieshouse.presentersapi.guard.RequestListGuard;
import uk.gov.companieshouse.presentersapi.service.PresenterValidationService;
import uk.gov.companieshouse.service.ServiceResult;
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
@ConditionalOnProperty(prefix = "feature", name = "endpoints-enabled", havingValue = "true")
public class PresenterValidationControllerImpl implements PresenterValidationRequestApi {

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

        final var formType = formTypeGuard.fromBody(validationRequest.getFormType());
        final var statements = RequestListGuard.guardStatements(validationRequest.getStatementIds());
        final var dataTypes = RequestListGuard.guardDataObjectTypes(validationRequest.getDataTypes());
        final var errors = Guarded.combinedErrors(formType, statements, dataTypes);

        if (errors.hasErrors()) {
            return responseEntityFactory.createResponse(ServiceResult.invalid(errors));
        }

        final var validationResult = presenterValidationService.validatePresenterDetails(validationRequest);

        return responseEntityFactory.createResponse(validationResult);
    }

}
