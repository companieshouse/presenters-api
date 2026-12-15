package uk.gov.companieshouse.presentersapi.service;

import java.util.Optional;
import uk.gov.companieshouse.api.acsp_manage_users.model.AcspMembership;

/**
 * Retrieves ACSP membership details from the acsp-manage-users-api through the private API SDK.
 */
public interface AcspUserService {

    /**
     * Retrieves the ACSP membership of a user, excluding removed memberships.
     *
     * @param userId           the CHS user ID, used for logging
     * @param passthroughToken the ERIC passthrough token identifying the user to the downstream API
     * @return the user's first returned ACSP membership, or empty if the downstream response has no memberships
     * @throws org.springframework.web.server.ResponseStatusException with status 502 if the downstream API returns
     *     an error or cannot be reached, or status 500 if the downstream API URI is invalid
     */
    Optional<AcspMembership> getAcspMembershipForUser(String userId, String passthroughToken);
}
