package uk.gov.companieshouse.presentersapi.service.impl;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import uk.gov.companieshouse.logging.Logger;
import uk.gov.companieshouse.presentersapi.exception.ExemptUserNotFoundException;
import uk.gov.companieshouse.presentersapi.cache.ExemptUserCache;
import uk.gov.companieshouse.presentersapi.model.dao.ExemptUserDao;
import uk.gov.companieshouse.service.ServiceResultStatus;

@ExtendWith(MockitoExtension.class)
class ExemptUserServiceImplTest {

    private static final String EMAIL = "test@example.com";
    private static final String ID = "6ba129e2939hf";

    @Mock
    private ExemptUserCache exemptUserCache;
    @Mock
    private Logger logger;

    private ExemptUserServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ExemptUserServiceImpl(exemptUserCache, logger);
    }

    @Test
    void shouldReturnExemptUserWhenFoundByEmail() {
        final var exemptUser = createExemptUserDao();
        when(exemptUserCache.findByEmail(EMAIL)).thenReturn(Optional.of(exemptUser));

        assertThat(service.getExemptUserByEmail(EMAIL), is(Optional.of(exemptUser)));
    }

    @Test
    void shouldReturnEmptyWhenNotFoundByEmail() {
        when(exemptUserCache.findByEmail(EMAIL)).thenReturn(Optional.empty());

        assertThat(service.getExemptUserByEmail(EMAIL), is(Optional.empty()));
    }

    @Test
    void shouldReturnExemptUserWhenFoundById() {
        final var exemptUser = createExemptUserDao();
        when(exemptUserCache.findById(ID)).thenReturn(Optional.of(exemptUser));

        assertThat(service.getExemptUserById(ID), is(Optional.of(exemptUser)));
    }

    @Test
    void shouldReturnEmptyWhenNotFoundById() {
        when(exemptUserCache.findById(ID)).thenReturn(Optional.empty());

        assertThat(service.getExemptUserById(ID), is(Optional.empty()));
    }

    @Test
    void shouldReturnMappedExemptUserDetailsWhenUserExists() {
        when(exemptUserCache.findByEmail(EMAIL)).thenReturn(Optional.of(createExemptUserDao()));

        final var result = service.getExemptUserDetails(EMAIL);

        assertThat(result.getStatus(), is(ServiceResultStatus.FOUND));
        assertThat(result.getData().getEmail(), is(EMAIL));
        assertThat(result.getData().getName(), is("test exempt"));
        assertThat(result.getData().getOrganisationName(), is("Exempt Test Ltd"));
    }

    @Test
    void shouldThrowExemptUserNotFoundExceptionWhenUserDoesNotExist() {
        when(exemptUserCache.findByEmail(EMAIL)).thenReturn(Optional.empty());

        final var exception = assertThrows(ExemptUserNotFoundException.class,
            () -> service.getExemptUserDetails(EMAIL));

        assertThat(exception.getMessage(), is("No exempt user details found"));
    }

    @Test
    void shouldReturnTrueWhenExemptUserExistsByEmail() {
        when(exemptUserCache.findByEmail(EMAIL)).thenReturn(Optional.of(createExemptUserDao()));

        assertThat(service.isExemptUserByEmail(EMAIL), is(true));
    }

    @Test
    void shouldReturnFalseWhenExemptUserDoesNotExistByEmail() {
        when(exemptUserCache.findByEmail(EMAIL)).thenReturn(Optional.empty());

        assertThat(service.isExemptUserByEmail(EMAIL), is(false));
    }

    @Test
    void shouldReturnTrueWhenExemptUserExistsById() {
        when(exemptUserCache.findById(ID)).thenReturn(Optional.of(createExemptUserDao()));

        assertThat(service.isExemptUserById(ID), is(true));
    }

    @Test
    void shouldReturnFalseWhenExemptUserDoesNotExistById() {
        when(exemptUserCache.findById(ID)).thenReturn(Optional.empty());

        assertThat(service.isExemptUserById(ID), is(false));
    }

    private ExemptUserDao createExemptUserDao() {
        final var exemptUserDao = new ExemptUserDao();
        exemptUserDao.setEmail(EMAIL);
        exemptUserDao.setId(ID);
        ReflectionTestUtils.setField(exemptUserDao, "forename", "test");
        ReflectionTestUtils.setField(exemptUserDao, "surname", "exempt");
        ReflectionTestUtils.setField(exemptUserDao, "organisation", "Exempt Test Ltd");
        return exemptUserDao;
    }
}
