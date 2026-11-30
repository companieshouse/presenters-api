package uk.gov.companieshouse.presentersapi.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import uk.gov.companieshouse.api.presenters.api.PresenterDetailsRequestApi;
import uk.gov.companieshouse.api.presenters.model.PresenterDetails;
import uk.gov.companieshouse.presentersapi.service.PresenterDetailsService;
import uk.gov.companieshouse.presentersapi.utils.RequestHelper;
import uk.gov.companieshouse.service.rest.response.ChResponseBody;
import uk.gov.companieshouse.service.rest.response.PluggableResponseEntityFactory;

@RestController
@ConditionalOnProperty(prefix = "feature", name = "endpoints-enabled", havingValue = "true")
public class PresenterDetailsControllerImpl implements PresenterDetailsRequestApi {

    private final PresenterDetailsService presenterDetailsService;
    private final PluggableResponseEntityFactory responseEntityFactory;

    public PresenterDetailsControllerImpl(final PresenterDetailsService presenterDetailsService, final PluggableResponseEntityFactory responseEntityFactory) {
        this.presenterDetailsService = presenterDetailsService;
        this.responseEntityFactory = responseEntityFactory;
    }

    @Override
    public ResponseEntity<ChResponseBody<PresenterDetails>> getPresenterDetails(final String formType, final String presenterType) {

        final var userId = RequestHelper.getChsUserId();

        final var serviceResult = presenterDetailsService.getPresenterDetails(userId, formType, presenterType);

        return responseEntityFactory.createResponse(serviceResult);
    }

}
