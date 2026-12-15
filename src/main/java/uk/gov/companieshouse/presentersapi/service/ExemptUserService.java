package uk.gov.companieshouse.presentersapi.service;

import org.springframework.stereotype.Service;
import uk.gov.companieshouse.api.presenters.model.Exempt;
import uk.gov.companieshouse.presentersapi.model.dao.ExemptUserDao;
import uk.gov.companieshouse.service.ServiceResult;

import java.util.Optional;

/**
 * Looks up exempt users from the exempt user repository.
 */
@Service
public interface ExemptUserService {

    /**
     * Retrieves an exempt user by email address.
     *
     * @param email the email address to match exactly; may be {@code null}
     * @return the exempt user, or empty if there is no match or the email is {@code null}
     */
    Optional<ExemptUserDao> getExemptUserByEmail(String email);

    /**
     * Retrieves the details of an exempt user by email address.
     *
     * @param email the email address to match exactly
     * @return a found result containing the exempt user's email, full name and organisation name, or a not-found
     *     result if there is no match
     */
    ServiceResult<Exempt> getExemptUserDetails(String email);

    /**
     * Retrieves an exempt user by record ID.
     *
     * @param id the exempt user record ID; may be {@code null}
     * @return the exempt user, or empty if there is no match or the ID is {@code null}
     */
    Optional<ExemptUserDao> getExemptUserById(String id);

    /**
     * Reports whether a user is exempt with the given email address.
     *
     * @param email the email address to match exactly
     * @return {@code true} if an exempt user has the email address
     */
    boolean isExemptUserByEmail(String email);

    /**
     * Reports whether a user is exempt with the given record ID.
     *
     * @param id the exempt user record ID
     * @return {@code true} if an exempt user has the ID
     */
    boolean isExemptUserById(String id);

}
