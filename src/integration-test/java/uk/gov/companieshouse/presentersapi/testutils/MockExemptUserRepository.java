package uk.gov.companieshouse.presentersapi.testutils;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import uk.gov.companieshouse.presentersapi.repository.ExemptUserRepository;

/**
 * Replaces the exempt user repository with a mock for full-context tests that do not need MongoDB.
 * The service loads exempt users at startup, so without this the context would fail to start.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@MockitoBean(types = ExemptUserRepository.class)
public @interface MockExemptUserRepository {
}
