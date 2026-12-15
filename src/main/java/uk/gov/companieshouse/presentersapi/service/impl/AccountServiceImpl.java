package uk.gov.companieshouse.presentersapi.service.impl;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import uk.gov.companieshouse.api.accounts.user.model.User;
import uk.gov.companieshouse.api.error.ApiErrorResponseException;
import uk.gov.companieshouse.api.handler.exception.URIValidationException;
import uk.gov.companieshouse.logging.Logger;
import uk.gov.companieshouse.presentersapi.client.InternalApiClientFactory;
import uk.gov.companieshouse.presentersapi.service.AccountService;

/**
 * Retrieves account user details from the Accounts API using API key authentication.
 */
@Service
public class AccountServiceImpl implements AccountService {

    private static final String USER_ID = "user_id";
    private static final String USER_DETAILS_URI_TEMPLATE = "/users/%s";

    private final Logger logger;
    private final InternalApiClientFactory apiClientFactory;

    public AccountServiceImpl(final Logger logger, final InternalApiClientFactory apiClientFactory) {
        this.logger = logger;
        this.apiClientFactory = apiClientFactory;
    }


    /**
     * Retrieves an account user from the Accounts API.
     *
     * @param userId the CHS user ID of the account user, also used for logging
     * @return the account user
     * @throws URIValidationException if the generated user URI is invalid
     * @throws org.springframework.web.server.ResponseStatusException with status 502 if the Accounts API client is
     *     not configured, or with the status returned by the Accounts API (or 502 if that status is not a valid HTTP
     *     status) if the request fails
     */
    public User getUserById(final String userId) throws URIValidationException {
        final Map<String, Object> logMap = Map.of(USER_ID, userId);
        try {
            final User user = apiClientFactory.createAccountClient()
                    .privateAccountsUserResourceHandler()
                    .getUserDetails(USER_DETAILS_URI_TEMPLATE.formatted(userId))
                    .execute()
                    .getData();
            logger.infoContext(userId, "Retrieved account user details", logMap);
            return user;
        } catch (final URIValidationException exception) {
            logger.errorContext(userId, "Invalid accounts user URI", exception, logMap);
            throw exception;
        } catch (final IllegalStateException exception) {
            logger.errorContext(userId, "Accounts API client configuration is unavailable", exception, logMap);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Accounts API is unavailable", exception);
         } catch (final ApiErrorResponseException exception) {
				 logger.errorContext(userId, "Accounts API returned an error", exception, logMap);
				 throw new ResponseStatusException(
					 toHttpStatusCode(exception, userId),
					 "Accounts API request failed",
					 exception);
        }
	}

    /** {@inheritDoc} */
    @Override
    public String getUserEmailByUserId(final String userId)
            throws URIValidationException {
        final Map<String, Object> logMap = Map.of(USER_ID, userId);
        final User user = getUserById(userId);
        if (user == null || user.getEmail().isBlank()) {
            logger.error("No account email found for user", logMap);
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No account email found for user");
        }
        return user.getEmail();
    }

    /**
     * Converts the status code returned by the Accounts API to an HTTP status, falling back to 502 if it is not a
     * valid HTTP status code.
     */
    private HttpStatusCode toHttpStatusCode(final ApiErrorResponseException exception, final String userId) {
        try {
            return HttpStatusCode.valueOf(exception.getStatusCode());
        } catch (final IllegalArgumentException invalidStatusCodeException) {
            logger.errorContext(userId,
                    "Accounts API returned an invalid HTTP status code",
                    invalidStatusCodeException,
                    Map.of(USER_ID, userId, "status_code", exception.getStatusCode()));
            return HttpStatus.BAD_GATEWAY;
        }
    }

}
