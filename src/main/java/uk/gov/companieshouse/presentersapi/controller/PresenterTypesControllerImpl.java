package uk.gov.companieshouse.presentersapi.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import uk.gov.companieshouse.api.presenters.api.PresenterTypesRequestApi;
import uk.gov.companieshouse.api.presenters.model.PresenterTypes;
import uk.gov.companieshouse.presentersapi.data.enums.PresenterType;
import uk.gov.companieshouse.presentersapi.service.PresenterTypesService;
import uk.gov.companieshouse.presentersapi.utils.RequestHelper;
import uk.gov.companieshouse.service.ServiceResult;
import uk.gov.companieshouse.service.ServiceResultStatus;
import uk.gov.companieshouse.service.rest.response.ChResponseBody;
import uk.gov.companieshouse.service.rest.response.PluggableResponseEntityFactory;

/**
 * Handles requests for the presenter types available to the current user for a form type.
 *
 * <p>Registered only when {@code feature.endpoints-enabled} is {@code true}.
 *
 */
@RestController
@ConditionalOnProperty(prefix = "feature", name = "endpoints-enabled", havingValue = "true")
public class PresenterTypesControllerImpl implements PresenterTypesRequestApi {

    private final PresenterTypesService presenterTypesService;
    private final PluggableResponseEntityFactory responseEntityFactory;

    /**
     * Creates the controller with the presenter types service and response factory.
     *
     * @param presenterTypesService service that determines the available presenter types
     * @param responseEntityFactory factory that converts service results into HTTP responses
     */
    public PresenterTypesControllerImpl(final PresenterTypesService presenterTypesService,
        final PluggableResponseEntityFactory responseEntityFactory) {
        this.presenterTypesService = presenterTypesService;
        this.responseEntityFactory = responseEntityFactory;
    }

    /**
     * Retrieves the available presenter types using the user ID and passthrough token from the request.
     *
     * <p>Successful results are mapped to presenter type codes; other results retain their status and errors.
     *
     * @param formType the form type code
     * @return 200 response containing the presenter type codes when the service result is
     *          {@link ServiceResultStatus#FOUND}.
     *         400 with validation errors when the form type is missing, invalid or unsupported.
     *         422 with eligibility errors when ACSP or exempt-user checks leave no available presenter types.
     * @throws org.springframework.web.server.ResponseStatusException
     *         400 if the passthrough token is missing or blank.
     *         401 if the request does not identify an OAuth2 user.
     *         500 if the exempt-user account lookup URI is invalid; or the status of a failed downstream API request.
     * @throws IllegalStateException if no request is bound to the current thread.
     */
    @Override
    public ResponseEntity<ChResponseBody<PresenterTypes>> getPresenterTypes(final String formType) {

        final var userId = RequestHelper.getChsUserId();
        final var passthroughToken = RequestHelper.requirePassthroughToken();

        final var serviceResult = presenterTypesService.getPresenterTypes(userId, formType, passthroughToken);

        if (ServiceResultStatus.FOUND == serviceResult.getStatus()) {
            final var presenterCodes = new PresenterTypes(serviceResult
                                                              .getData()
                                                              .stream()
                                                              .map(PresenterType::code)
                                                              .toList());
            return responseEntityFactory.createResponse(ServiceResult.found(presenterCodes));
        }
        else {
            // convert the 'error' result to a response entity with the same status and errors
            return responseEntityFactory.createResponse(new ServiceResult<>(serviceResult.getStatus(), serviceResult.getErrors()));
        }

    }
}
