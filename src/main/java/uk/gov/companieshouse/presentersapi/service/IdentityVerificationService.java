package uk.gov.companieshouse.presentersapi.service;

import uk.gov.companieshouse.api.handler.exception.URIValidationException;
import uk.gov.companieshouse.api.identityverification.model.Identity;
import uk.gov.companieshouse.api.identityverification.model.Uvid;

/**
 * Retrieves verified identity details through the private API SDK.
 */
public interface IdentityVerificationService {

    /**
     * Retrieves the identity associated with a Companies House user.
     *
     * @param userId the Companies House user ID
     * @return the user's identity details
     * @throws URIValidationException if the identity-verification API URI is invalid
     */
    Identity getIdentityByUserId(String userId) throws URIValidationException;

    /**
     * Retrieves the active personal code associated with an identity.
     *
     * @param identityId the identity ID
     * @return the identity's active UVID
     * @throws URIValidationException if the UVID lookup API URI is invalid
     */
    Uvid getActiveUvidByIdentityId(String identityId) throws URIValidationException;
}
