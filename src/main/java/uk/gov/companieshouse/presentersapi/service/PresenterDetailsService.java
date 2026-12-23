package uk.gov.companieshouse.presentersapi.service;

import uk.gov.companieshouse.api.presenters.model.PresenterDetails;
import uk.gov.companieshouse.presentersapi.data.enums.FormType;
import uk.gov.companieshouse.presentersapi.data.enums.PresenterType;
import uk.gov.companieshouse.service.ServiceResult;

/**
 * Builds the details of a presenter, and the statements they may make, for a given form type and presenter type.
 */
public interface PresenterDetailsService {

    /**
     * Return a list of statements and presenter information.
     *
     * @param userId           the CHS user ID
     * @param formType         the guarded form type
     * @param presenterType    the guarded presenter type
     * @return a found result containing the statements and presenter information, or an error result for an
     *     ineligible presenter
     * @throws org.springframework.web.server.ResponseStatusException if a downstream API request fails or returns
     *     incomplete details, or if the ERIC passthrough token is required but missing
     */
    ServiceResult<PresenterDetails> getPresenterDetails(
        String userId, FormType formType, PresenterType presenterType);
}
