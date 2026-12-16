package uk.gov.companieshouse.presentersapi.service.impl;

import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import uk.gov.companieshouse.api.presenters.model.Exempt;
import uk.gov.companieshouse.logging.Logger;
import uk.gov.companieshouse.presentersapi.exception.ExemptUserNotFoundException;
import uk.gov.companieshouse.presentersapi.cache.ExemptUserCache;
import uk.gov.companieshouse.presentersapi.model.dao.ExemptUserDao;
import uk.gov.companieshouse.presentersapi.service.ExemptUserService;
import uk.gov.companieshouse.service.ServiceResult;

/**
 * Looks up exempt users from the in-memory {@link ExemptUserCache}; no database queries are made per request.
 */
@Service
public class ExemptUserServiceImpl implements ExemptUserService {

    private final ExemptUserCache exemptUserCache;
    private final Logger logger;

    public ExemptUserServiceImpl(final ExemptUserCache exemptUserCache, final Logger logger) {
        this.exemptUserCache = exemptUserCache;
        this.logger = logger;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<ExemptUserDao> getExemptUserByEmail(final String email) {
        final Map<String, Object> logMap = Map.of("email", email);
        final var exemptUser = exemptUserCache.findByEmail(email);
        if (exemptUser.isPresent()) {
            logger.infoContext(email, "Retrieved exempt user by email: ", logMap);
        } else {
            logger.infoContext(email, "No Such exempt user with email: ", logMap);
        }
        return exemptUser;
    }

    /** {@inheritDoc} */
    @Override
    public ServiceResult<Exempt> getExemptUserDetails(final String email) {
        return getExemptUserByEmail(email)
            .map(this::mapExemptUserDaoToExempt)
            .map(ServiceResult::found)
            .orElseThrow(() -> new ExemptUserNotFoundException("No exempt user details found"));
    }

    /** {@inheritDoc} */
    @Override
    public Optional<ExemptUserDao> getExemptUserById(final String id) {
        final Map<String, Object> logMap = Map.of("id", id);
        final var exemptUser = exemptUserCache.findById(id);
        if (exemptUser.isPresent()) {
            logger.infoContext(id, "Retrieved exempt user by id: ", logMap);
        } else {
            logger.infoContext(id, "No Such exempt user with id: ", logMap);
        }
        return exemptUser;
    }

    /** {@inheritDoc} */
    @Override
    public boolean isExemptUserByEmail(final String email) {
        return exemptUserCache.findByEmail(email).isPresent();
    }

    /** {@inheritDoc} */
    @Override
    public boolean isExemptUserById(final String id) {
        return exemptUserCache.findById(id).isPresent();
    }

    /**
     * Maps an exempt user record to the exempt presenter details returned by the API.
     */
    private Exempt mapExemptUserDaoToExempt(final ExemptUserDao exemptUserDao) {
        final var exempt = new Exempt();
        exempt.setEmail(exemptUserDao.getEmail());
        exempt.setName(exemptUserDao.getFullName());
        exempt.setOrganisationName(exemptUserDao.getOrganisation());
        return exempt;
    }
}
