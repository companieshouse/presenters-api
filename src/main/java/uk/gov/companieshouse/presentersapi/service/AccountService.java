package uk.gov.companieshouse.presentersapi.service;

import uk.gov.companieshouse.api.handler.exception.URIValidationException;


/**
 * Retrieves details of CHS accounts, used to identify exempt users by their account email address.
 */
public interface AccountService {
	/**
	 * Retrieves the email address of a user.
	 *
	 * @param userId the CHS user ID used to retrieve the account user and for logging
	 * @return the account user's email address
	 * @throws URIValidationException if the generated user URI is invalid
	 * @throws org.springframework.web.server.ResponseStatusException if the Accounts API is unavailable or returns an
	 *     error, or with status 404 if the user has no email address
	 */
	String getUserEmailByUserId(String userId)  throws URIValidationException;
}
