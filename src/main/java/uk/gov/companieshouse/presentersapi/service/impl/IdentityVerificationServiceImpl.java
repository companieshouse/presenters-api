package uk.gov.companieshouse.presentersapi.service.impl;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import uk.gov.companieshouse.api.InternalApiClient;
import uk.gov.companieshouse.api.error.ApiErrorResponseException;
import uk.gov.companieshouse.api.handler.exception.URIValidationException;
import uk.gov.companieshouse.api.identityverification.model.Identity;
import uk.gov.companieshouse.api.identityverification.model.Uvid;
import uk.gov.companieshouse.logging.Logger;
import uk.gov.companieshouse.presentersapi.client.InternalApiClientFactory;
import uk.gov.companieshouse.presentersapi.exception.PresenterNotVerifiedException;
import uk.gov.companieshouse.presentersapi.service.IdentityVerificationService;

/**
 * Retrieves individual identity and active personal code details from the identity-verification API.
 */
@Service
public class IdentityVerificationServiceImpl implements IdentityVerificationService {

    private static final String IDENTITY_BY_USER_ID_URI = "/verification/identities";
    private static final String UVIDS_BY_IDENTITY_ID_URI = "/verification/identities/%s/uvids";

    private final InternalApiClientFactory apiClientFactory;
    private final Logger logger;

    /**
     * Creates the service with an internal API client factory and logger.
     *
     * @param apiClientFactory factory for identity-verification API clients
     * @param logger logger for lookup results and errors
     */
    public IdentityVerificationServiceImpl(InternalApiClientFactory apiClientFactory, Logger logger) {
        this.apiClientFactory = apiClientFactory;
        this.logger = logger;
    }

    /**
     * Retrieves the identity associated with a CHS user.
     *
     * @param userId the CHS user ID
     * @return the identity returned by the identity-verification API
     * @throws URIValidationException if the identity-verification URI is invalid
     * @throws PresenterNotVerifiedException if the API returns HTTP 404
     * @throws ResponseStatusException if the API returns another error status
     */
    @Override
    public Identity getIdentityByUserId(String userId) throws URIValidationException {
        Map<String, Object> logMap = Map.of("user_id", userId);
        try {
            InternalApiClient apiClient = apiClientFactory.create();
            Identity identity = apiClient.privateIdentityVerificationResourceHandler()
                    .findIdentityByUserId(IDENTITY_BY_USER_ID_URI, userId)
                    .execute()
                    .getData();
            logger.infoContext(userId, "Retrieved identity-verification details", logMap);
            return identity;
        } catch (URIValidationException exception) {
            logger.errorContext(userId, "Invalid identity-verification URI", exception, logMap);
            throw exception;
        } catch (ApiErrorResponseException exception) {
            logger.errorContext(userId, "Identity-verification API returned an error", exception, logMap);
            if (exception.getStatusCode() == HttpStatus.NOT_FOUND.value()) {
                throw new PresenterNotVerifiedException("User has not completed their identity verification");
            }
            throw new ResponseStatusException(
                    HttpStatusCode.valueOf(exception.getStatusCode()),
                    "Identity-verification API request failed",
                    exception);
        }
    }

    /**
     * Retrieves the single active personal code associated with an identity.
     *
     * @param identityId the identity ID used to look up active UVIDs
     * @return the active UVID returned by the identity-verification API
     * @throws URIValidationException if the UVID lookup URI is invalid
     * @throws PresenterNotVerifiedException if the API returns HTTP 404 or no active UVIDs
     * @throws ResponseStatusException with HTTP 502 if the response payload or UVID list is null, HTTP 422
     *         if it contains more than one UVID, or the downstream status for other API errors
     */
    @Override
    public Uvid getActiveUvidByIdentityId(String identityId)
            throws URIValidationException {
        Map<String, Object> logMap = Map.of("identity_id", identityId);
        try {
            InternalApiClient apiClient = apiClientFactory.create();
            final var uvidResponse = apiClient.privateIdentityVerificationResourceHandler()
                    .findUvidsByIdentityId(UVIDS_BY_IDENTITY_ID_URI.formatted(identityId), true)
                    .execute()
                    .getData();

            if (uvidResponse == null || uvidResponse.getData() == null) {
                logger.error("Identity-verification returned an incomplete personal code response", logMap);
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "Identity-verification returned incomplete personal code details");
            }
            final var activeUvids = uvidResponse.getData();
            if (activeUvids.isEmpty()) {
                logger.error("No active personal code was found for the identity", logMap);
                throw new PresenterNotVerifiedException("User does not have an active personal code");
            }
            if (activeUvids.size() > 1) {
                logger.error("More than one active UVID was found for the identity", logMap);
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                        "More than one active UVID was found for the identity");
            }

            logger.infoContext(identityId, "Retrieved active UVID for identity", logMap);
            return activeUvids.getFirst();
        } catch (URIValidationException exception) {
            logger.errorContext(identityId, "Invalid UVID lookup URI", exception, logMap);
            throw exception;
        } catch (ApiErrorResponseException exception) {
            logger.errorContext(identityId, "Identity-verification API returned an error", exception, logMap);
            if (exception.getStatusCode() == HttpStatus.NOT_FOUND.value()) {
                throw new PresenterNotVerifiedException("User does not have an active personal code");
            }
            throw new ResponseStatusException(
                    HttpStatusCode.valueOf(exception.getStatusCode()),
                    "Identity-verification API request failed",
                    exception);
        }
    }
}
