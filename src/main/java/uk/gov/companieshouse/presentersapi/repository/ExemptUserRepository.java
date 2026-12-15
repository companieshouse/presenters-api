package uk.gov.companieshouse.presentersapi.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import uk.gov.companieshouse.presentersapi.model.dao.ExemptUserDao;

import java.util.Optional;

/**
 * MongoDB access to exempt users. Request handling reads exempt users through {@code ExemptUserCache} rather than
 * querying this repository directly.
 */
@Repository
public interface ExemptUserRepository extends MongoRepository<ExemptUserDao, String> {

    /**
     * Finds an exempt user by email address.
     *
     * @param email the email address to match
     * @return the exempt user, or empty if there is no match
     */
    Optional<ExemptUserDao> findByEmail(String email);

    /**
     * Reports whether an exempt user exists with the given email address.
     *
     * @param email the email address to match
     * @return {@code true} if an exempt user has the email address
     */
    boolean existsByEmail(String email);

}
