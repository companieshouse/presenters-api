package uk.gov.companieshouse.presentersapi.service;

import org.springframework.stereotype.Service;
import uk.gov.companieshouse.api.presenters.model.Exempt;
import uk.gov.companieshouse.presentersapi.model.dao.ExemptUserDao;
import uk.gov.companieshouse.service.ServiceResult;

import java.util.Optional;

@Service
public interface ExemptUserService {

    Optional<ExemptUserDao> getExemptUserByEmail(String email);

    ServiceResult<Exempt> getExemptUserDetails(String email);

    Optional<ExemptUserDao> getExemptUserById(String id);

    boolean isExemptUserByEmail(String email);

    boolean isExemptUserById(String id);

}
