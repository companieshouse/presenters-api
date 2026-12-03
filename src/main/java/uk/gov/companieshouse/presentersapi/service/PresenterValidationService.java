package uk.gov.companieshouse.presentersapi.service;

import uk.gov.companieshouse.api.presenters.model.ValidationRequest;
import uk.gov.companieshouse.api.presenters.model.ValidationResponse;
import uk.gov.companieshouse.service.ServiceResult;

/**
 * Applies presenter business rules to request details that have already passed the request guards.
 */
public interface PresenterValidationService {

    /**
     * Determines the presenter types permitted for the supplied form, then checks whether one of them matches both the
     * complete submitted data type set and a complete valid statement combination.
     *
     * @param validationRequest request whose form type, data types and statement identifiers have passed the request
     *                          guards
     * @return a found result containing a VALID response when a presenter matches; otherwise an unprocessable result
     *     containing the first business-rule error, located at {@code $.form_type} when no presenter type is permitted,
     *     at {@code $.data_types} when no permitted presenter matches the data types, or at {@code $.statement_ids}
     *     when no data-matching presenter matches the statements
     * @throws IllegalStateException if the form type or either list has not passed the request guards (i.e. if the
     *                               method is not called via the controller, e.g. in tests)
     */
    ServiceResult<ValidationResponse> validatePresenterDetails(final ValidationRequest validationRequest);
}
