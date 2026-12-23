package uk.gov.companieshouse.presentersapi.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import uk.gov.companieshouse.api.presenters.api.PresenterDetailsRequestApi;
import uk.gov.companieshouse.api.presenters.model.PresenterDetails;
import uk.gov.companieshouse.presentersapi.annotation.FeatureFlag;
import uk.gov.companieshouse.presentersapi.data.enums.FormType;
import uk.gov.companieshouse.presentersapi.data.enums.PresenterType;
import uk.gov.companieshouse.presentersapi.guard.FormTypeGuard;
import uk.gov.companieshouse.presentersapi.guard.Guarded;
import uk.gov.companieshouse.presentersapi.guard.PresenterTypeGuard;
import uk.gov.companieshouse.presentersapi.service.PresenterDetailsService;
import uk.gov.companieshouse.presentersapi.utils.RequestHelper;
import uk.gov.companieshouse.service.ServiceResult;
import uk.gov.companieshouse.service.rest.err.Errors;
import uk.gov.companieshouse.service.rest.response.ChResponseBody;
import uk.gov.companieshouse.service.rest.response.PluggableResponseEntityFactory;

/**
 * REST controller for retrieving the presenter details of the authenticated user as a presenter of a form, together
 * with the statements that presenter type may make on that form.
 *
 * <p>The CHS user ID is taken from the authenticated request and the lookup is delegated to
 * {@link PresenterDetailsService}. The service result is mapped to an HTTP response with caching disabled.
 *
 * <p>HTTP status semantics:
 * <ul>
 *     <li>{@code 200}: the presenter details and permitted statements were found.</li>
 *     <li>{@code 400}: the form type or presenter type is missing or unknown.</li>
 *     <li>{@code 401}: the request is not made by an OAuth2 user.</li>
 *     <li>{@code 422}: the presenter type is not valid for the form type, or the user does not qualify as that
 *     presenter type (not an exempt user, or not an active member of an active ACSP).</li>
 *     <li>{@code 500}/{@code 502}: a downstream URI is invalid, or a downstream service is unavailable or returned
 *     incomplete details.</li>
 * </ul>
 */
@RestController
@FeatureFlag("endpoints-enabled")
public class PresenterDetailsControllerImpl implements PresenterDetailsRequestApi {

    private final PresenterDetailsService presenterDetailsService;
    private final PluggableResponseEntityFactory responseEntityFactory;
    private final FormTypeGuard formTypeGuard;
    private final PresenterTypeGuard presenterTypeGuard;

    public PresenterDetailsControllerImpl(final PresenterDetailsService presenterDetailsService,
        final PluggableResponseEntityFactory responseEntityFactory, final FormTypeGuard formTypeGuard,
        final PresenterTypeGuard presenterTypeGuard) {
        this.presenterDetailsService = presenterDetailsService;
        this.responseEntityFactory = responseEntityFactory;
        this.formTypeGuard = formTypeGuard;
        this.presenterTypeGuard = presenterTypeGuard;
    }

    /**
     * Retrieves the presenter details of the authenticated user for the given form type and presenter type.
     *
     * @param formType the form type code
     * @param presenterType the presenter type
     * @return a service result containing the presenter details and permitted statements, or the errors explaining
     *     why they could not be provided
     * @throws org.springframework.web.server.ResponseStatusException with status 401 if the request is not made by
     *     an OAuth2 user
     */
    @Override
    public ResponseEntity<ChResponseBody<PresenterDetails>> getPresenterDetails(final String formType, final String presenterType) {

        final var guards = guardForBadRequest(formType, presenterType);
        final var errors = guards.errors();
        if (errors.hasErrors()) {
            return responseEntityFactory.createResponse(ServiceResult.invalid(errors));
        }

        final var userId = RequestHelper.getChsUserId();

        final var serviceResult = presenterDetailsService.getPresenterDetails(
            userId, guards.guardedFormType().value(), guards.guardedPresenterType().value());

        return responseEntityFactory.createResponse(serviceResult);
    }

    private PresenterDetailsGuards guardForBadRequest(final String formType, final String presenterType) {
        final var guardedFormType = formTypeGuard.fromQuery(formType);
        final var guardedPresenterType = presenterTypeGuard.fromQuery(presenterType);

        return new PresenterDetailsGuards(guardedFormType, guardedPresenterType);
    }

    private record PresenterDetailsGuards(Guarded<FormType> guardedFormType, Guarded<PresenterType> guardedPresenterType) {
        private Errors errors() {
            return Guarded.combinedErrors(guardedFormType, guardedPresenterType);
        }
    }
}
