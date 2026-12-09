package uk.gov.companieshouse.presentersapi.service.impl;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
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
    void setUp(){
        this.service = new ExemptUserServiceImpl(repository, logger);
    }

    @Test
    void returnsExemptUserByEmail() {
        ExemptUserDao mockUser = new ExemptUserDao();
        mockUser.setEmail("test@example.com");
        when(repository.findByEmail("test@example.com")).thenReturn(Optional.of(mockUser));

        Optional<ExemptUserDao> result = service.getExemptUserByEmail("test@example.com");

        assertThat(result).isPresent();
        assertThat(result.get().getEmail()).isEqualTo("test@example.com");
        verify(repository).findByEmail("test@example.com");
    }

    @Test
    void returnsExemptUserById() {
        ExemptUserDao mockUser = new ExemptUserDao();
        mockUser.setId("6ba129e2939hf");

        when(repository.findById("id")).thenReturn(Optional.of(mockUser));
        Optional<ExemptUserDao> result = service.getExemptUserById("id");

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo("6ba129e2939hf");
        verify(repository).findById("id");
    }

    @Test
    void returnsNoSuchExemptUserWhenGettingByEmail() {
        when(repository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        Optional<ExemptUserDao> result = service.getExemptUserByEmail("missing@example.com");

        assertThat(result).isEmpty();
        verify(repository).findByEmail("missing@example.com");
        verify(logger).infoContext(
                "missing@example.com",
                "No Such exempt user with email: ",
                Map.of("email", "missing@example.com"));
    }

    @Test
    void shouldThrowExemptUserNotFoundWhenExemptUserDoesNotExist() {
        when(repository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getExemptUserDetails("missing@example.com"))
            .isInstanceOf(ExemptUserNotFoundException.class)
            .hasMessage("No exempt user details found");

        verify(repository).findByEmail("missing@example.com");
        verifyNoMoreInteractions(repository);
    }

    @Test
    void shouldReturnMappedExemptUserWhenUserExists() {
        final var exemptUserDao = createExemptUserDao();
        when(repository.findByEmail("test@example.com")).thenReturn(Optional.of(exemptUserDao));

        final var result = service.getExemptUserDetails("test@example.com");

        assertThat(result.getStatus()).isEqualTo(ServiceResultStatus.FOUND);
        assertThat(result.getData().getEmail()).isEqualTo("test@example.com");
        assertThat(result.getData().getName()).isEqualTo("test exempt");
        assertThat(result.getData().getOrganisationName()).isEqualTo("Exempt Test Ltd");
        verify(repository).findByEmail("test@example.com");
        verifyNoMoreInteractions(repository);
    }

    @Test
    void shouldReturnInternalServerErrorWhenExemptUserEmailIsNotUnique() {
        final var cause = new IncorrectResultSizeDataAccessException(1, 2);
        when(repository.findByEmail("test@example.com")).thenThrow(cause);

        assertThatThrownBy(() -> service.getExemptUserDetails("test@example.com"))
                .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
                    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
                    assertThat(exception.getCause()).isSameAs(cause);
                });
    }

    @Test
    void shouldReturnServiceUnavailableWhenExemptUserLookupFails() {
        final var cause = new DataAccessResourceFailureException("mongo unavailable");
        when(repository.findByEmail("test@example.com")).thenThrow(cause);

        assertThatThrownBy(() -> service.getExemptUserDetails("test@example.com"))
                .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
                    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                    assertThat(exception.getCause()).isSameAs(cause);
                });
    }

    private ExemptUserDao createExemptUserDao() {
        final var exemptUserDao = new ExemptUserDao();
        exemptUserDao.setEmail("test@example.com");
        ReflectionTestUtils.setField(exemptUserDao, "forename", "test");
        ReflectionTestUtils.setField(exemptUserDao, "surname", "exempt");
        ReflectionTestUtils.setField(exemptUserDao, "organisation", "Exempt Test Ltd");
        return exemptUserDao;
    }

    @Test
    void returnsNoSuchExemptUserWhenGettingById() {
        when(repository.findById("missing-id")).thenReturn(Optional.empty());

        Optional<ExemptUserDao> result = service.getExemptUserById("missing-id");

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
    void shouldReturnNotFoundExemptUserDetailsWhenUserDoesNotExist() {
        when(exemptUserCache.findByEmail(EMAIL)).thenReturn(Optional.empty());

        final var result = service.getExemptUserDetails(EMAIL);

        assertThat(result.getStatus(), is(ServiceResultStatus.NOT_FOUND));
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
