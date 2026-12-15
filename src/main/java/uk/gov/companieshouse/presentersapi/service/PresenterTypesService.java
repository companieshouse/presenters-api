package uk.gov.companieshouse.presentersapi.service;

import java.util.EnumSet;
import uk.gov.companieshouse.presentersapi.data.enums.PresenterType;
import uk.gov.companieshouse.service.ServiceResult;

public interface PresenterTypesService {

    /**
     * Gets the presenter types allowed for a form and eligible for the user.
     *
     * <p>The types permitted by the presenter-type matrix are filtered by user eligibility:
     * {@link PresenterType#ACSP} requires an active membership of an active ACSP, and
     * {@link PresenterType#OFFICIAL_RECEIVER} requires the user to be exempt. Eligibility errors are returned
     * only if filtering leaves no presenter types.
     *
     * @param userId the Companies House user ID
     * @param formType the form type code to validate
     * @param passthroughToken the ERIC passthrough token used for the ACSP membership lookup
     * @return a found result with the eligible presenter types; an invalid result if the form type is
     *         missing, invalid or unsupported; or an unprocessable result if eligibility checks remove
     *         all presenter types
     * @throws org.springframework.web.server.ResponseStatusException if a downstream request fails,
     *         or if the account lookup URI is invalid
     */
    ServiceResult<EnumSet<PresenterType>> getPresenterTypes(String userId, String formType, String passthroughToken);
}
