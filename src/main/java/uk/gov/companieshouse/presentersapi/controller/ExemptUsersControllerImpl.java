package uk.gov.companieshouse.presentersapi.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import uk.gov.companieshouse.api.presenters.api.ExemptUserRequestApi;
import uk.gov.companieshouse.api.presenters.model.Exempt;
import uk.gov.companieshouse.presentersapi.service.ExemptUserService;
import uk.gov.companieshouse.service.rest.response.ChResponseBody;
import uk.gov.companieshouse.service.rest.response.PluggableResponseEntityFactory;

@RestController
@ConditionalOnProperty(prefix = "feature", name = "endpoints-enabled", havingValue = "true")
public class ExemptUsersControllerImpl implements ExemptUserRequestApi {

    private final PluggableResponseEntityFactory responseEntityFactory;
    private final ExemptUserService exemptUserService;

    public ExemptUsersControllerImpl(final PluggableResponseEntityFactory responseEntityFactory,
                                     final ExemptUserService exemptUserService) {
        this.responseEntityFactory = responseEntityFactory;
        this.exemptUserService = exemptUserService;
    }

    @Override
    public ResponseEntity<ChResponseBody<Exempt>> getExemptUserDetails(final String email) {
        final var serviceResult = exemptUserService.getExemptUserDetails(email);

        return responseEntityFactory.createResponse(serviceResult);
    }
}
