package uk.gov.companieshouse.presentersapi.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import uk.gov.companieshouse.api.presenters.api.ExemptUserRequestApi;
import uk.gov.companieshouse.api.presenters.model.Exempt;
import uk.gov.companieshouse.presentersapi.annotation.FeatureFlag;
import uk.gov.companieshouse.presentersapi.service.ExemptUserService;
import uk.gov.companieshouse.service.rest.response.ChResponseBody;
import uk.gov.companieshouse.service.rest.response.PluggableResponseEntityFactory;

/**
 * REST controller for retrieving the details of an exempt user by email address.
 *
 * <p>The lookup is delegated to {@link ExemptUserService} and the service result is mapped to an HTTP response:
 * {@code 200} with the exempt user's details if found, otherwise {@code 404}.
 */
@RestController
@FeatureFlag("endpoints-enabled")
public class ExemptUserControllerImpl implements ExemptUserRequestApi {

    private final PluggableResponseEntityFactory responseEntityFactory;
    private final ExemptUserService exemptUserService;

    public ExemptUserControllerImpl(final PluggableResponseEntityFactory responseEntityFactory,
                                     final ExemptUserService exemptUserService) {
        this.responseEntityFactory = responseEntityFactory;
        this.exemptUserService = exemptUserService;
    }

    /**
     * Retrieves the details of the exempt user with the given email address.
     *
     * @param email the exempt user's email address
     * @return an HTTP response containing the exempt user's details, or a not-found response if there is no such
     *     exempt user
     */
    @Override
    public ResponseEntity<ChResponseBody<Exempt>> getExemptUserDetails(final String email) {
        final var serviceResult = exemptUserService.getExemptUserDetails(email);

        return responseEntityFactory.createResponse(serviceResult);
    }
}
