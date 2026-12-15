package uk.gov.companieshouse.presentersapi.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import uk.gov.companieshouse.presentersapi.model.dao.ExemptUserDao;

/**
 * MongoDB access to exempt users. Request handling reads exempt users through {@code ExemptUserCache} rather than
 * querying this repository directly.
 */
@Repository
public interface ExemptUserRepository extends MongoRepository<ExemptUserDao, String> {

}
