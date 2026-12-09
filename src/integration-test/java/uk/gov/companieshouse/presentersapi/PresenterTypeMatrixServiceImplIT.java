package uk.gov.companieshouse.presentersapi;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import uk.gov.companieshouse.presentersapi.testutils.MockExemptUserRepository;
import uk.gov.companieshouse.presentersapi.data.enums.FormType;
import uk.gov.companieshouse.presentersapi.data.enums.PresenterType;
import uk.gov.companieshouse.presentersapi.service.impl.PresenterTypeMatrixServiceImpl;

/**
 * Verifies PresenterTypeMatrixServiceImpl is wired with the BiMap beans populated from the reference data YAML files.
 */
@MockExemptUserRepository
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class PresenterTypeMatrixServiceImplIT {

    @Autowired
    private PresenterTypeMatrixServiceImpl service;

    @Test
    void shouldResolvePresenterTypesForFormTypeWithMappedPresenters() {
        assertThat(service.presenterTypesAllowedFor(FormType.AD01),
                   containsInAnyOrder(PresenterType.OFFICER_EMPLOYEE,
                                      PresenterType.CORPORATE_OFFICER_EMPLOYEE,
                                      PresenterType.JUDICIAL_FACTOR,
                                      PresenterType.OFFICER_EMPLOYEE_SAME_GROUP,
                                      PresenterType.ACSP,
                                      PresenterType.OFFICIAL_RECEIVER));
    }

    @Test
    void shouldReturnEmptySetForFormTypeWhoseFormGroupHasNoPresenterTypes() {
        assertThat(service.presenterTypesAllowedFor(FormType.WU15), is(empty()));
    }

    @Test
    void shouldRejectNullFormType() {
        assertThrows(NullPointerException.class, () -> service.presenterTypesAllowedFor(null));
    }
}
