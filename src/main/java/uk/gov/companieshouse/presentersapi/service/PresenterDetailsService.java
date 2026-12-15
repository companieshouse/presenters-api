package uk.gov.companieshouse.presentersapi.service;

import uk.gov.companieshouse.api.presenters.model.PresenterDetails;
import uk.gov.companieshouse.service.ServiceResult;

/**
 * Builds the details of a presenter, and the statements they may make, for a given form type and presenter type.
 */
public interface PresenterDetailsService {

    /**
     * Return a list of statements and presenter information.
     *
     * @param userId           the CHS user ID
     * @param formType         the form type code
     * @param presenterType    the presenter type
     * @return a found result containing the statements and presenter information, or a validation error result if
     *     the form type is missing, unknown or belongs to an unsupported form group
     * @throws uk.gov.companieshouse.presentersapi.exception.PresenterTypeNotFoundException if the presenter type is
     *     not recognised
     * @throws uk.gov.companieshouse.presentersapi.exception.PresenterTypeNotValidException if the presenter type is
     *     not permitted for the form type
     * @throws uk.gov.companieshouse.presentersapi.exception.PresenterNotValidAcspException if the presenter type is
     *     ACSP and the user is not an active member of an active ACSP
     * @throws uk.gov.companieshouse.presentersapi.exception.PresenterNotExemptException if the presenter type is
     *     one of exempt and the user is not an exempt user
     * @throws uk.gov.companieshouse.presentersapi.exception.PresenterNotVerifiedException if the presenter type
     *     requires identity verification and the user is not verified or has no active UVID
     * @throws org.springframework.web.server.ResponseStatusException if a downstream API request fails or returns
     *     incomplete details, or if the ERIC passthrough token is required but missing
     */
    ServiceResult<PresenterDetails> getPresenterDetails(
        String userId, String formType, String presenterType);
}
