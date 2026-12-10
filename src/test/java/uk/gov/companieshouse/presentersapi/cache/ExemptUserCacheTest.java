package uk.gov.companieshouse.presentersapi.cache;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import uk.gov.companieshouse.logging.Logger;
import uk.gov.companieshouse.presentersapi.model.dao.ExemptUserDao;
import uk.gov.companieshouse.presentersapi.repository.ExemptUserRepository;

@ExtendWith(MockitoExtension.class)
class ExemptUserCacheTest {

    @Mock
    private ExemptUserRepository repository;
    @Mock
    private Logger logger;

    private static final Instant LOADED_AT = Instant.parse("2026-12-08T10:00:00Z");

    private ExemptUserCache cache;

    @BeforeEach
    void setUp() {
        cache = new ExemptUserCache(repository, logger, Clock.fixed(LOADED_AT, ZoneOffset.UTC));
    }

    @Test
    void shouldFindLoadedUserByEmailAndById() {
        final var user = createUser("id-1", "one@example.com");
        when(repository.findAll()).thenReturn(List.of(user));

        cache.loadOnStartup();

        assertThat(cache.findByEmail("one@example.com"), is(Optional.of(user)));
        assertThat(cache.findById("id-1"), is(Optional.of(user)));
    }

    @Test
    void shouldReturnEmptyWhenUserNotLoaded() {
        when(repository.findAll()).thenReturn(List.of(createUser("id-1", "one@example.com")));

        cache.loadOnStartup();

        assertThat(cache.findByEmail("missing@example.com"), is(Optional.empty()));
        assertThat(cache.findById("missing"), is(Optional.empty()));
    }

    @Test
    void shouldReturnEmptyWhenLookupKeysAreNull() {
        when(repository.findAll()).thenReturn(List.of());

        cache.loadOnStartup();

        assertThat(cache.findByEmail(null), is(Optional.empty()));
        assertThat(cache.findById(null), is(Optional.empty()));
    }

    @Test
    void shouldFailStartupWhenDatabaseUnreachable() {
        final var cause = new DataAccessResourceFailureException("mongo unavailable");
        when(repository.findAll()).thenThrow(cause);

        final var thrown = assertThrows(DataAccessResourceFailureException.class, () -> cache.loadOnStartup());

        assertThat(thrown, is(cause));
    }

    @Test
    void shouldPickUpChangesWhenRefreshed() {
        final var user = createUser("id-1", "one@example.com");
        when(repository.findAll()).thenReturn(List.of()).thenReturn(List.of(user));
        cache.loadOnStartup();
        assertThat(cache.findByEmail("one@example.com"), is(Optional.empty()));

        cache.refresh();

        assertThat(cache.findByEmail("one@example.com"), is(Optional.of(user)));
        assertThat(cache.findById("id-1"), is(Optional.of(user)));
    }

    @Test
    void shouldKeepPreviousDataAndLogErrorWhenRefreshFails() {
        final var user = createUser("id-1", "one@example.com");
        final var cause = new DataAccessResourceFailureException("mongo unavailable");
        when(repository.findAll()).thenReturn(List.of(user)).thenThrow(cause);
        cache.loadOnStartup();

        cache.refresh();

        assertThat("Previously loaded user should still be served",
                cache.findByEmail("one@example.com"), is(Optional.of(user)));
        verify(logger).error(contains("Failed to refresh exempt users; continuing to use data loaded at "
                + LOADED_AT), eq(cause));
    }

    @Test
    void shouldKeepPreviousDataWhenRefreshFailsWithNonDataAccessException() {
        final var user = createUser("id-1", "one@example.com");
        when(repository.findAll()).thenReturn(List.of(user)).thenThrow(new IllegalStateException("mapping"));
        cache.loadOnStartup();

        cache.refresh();

        assertThat(cache.findById("id-1"), is(Optional.of(user)));
    }

    @Test
    void shouldUseFirstRecordAndLogErrorWhenEmailIsDuplicated() {
        final var first = createUser("id-1", "dup@example.com");
        final var second = createUser("id-2", "dup@example.com");
        when(repository.findAll()).thenReturn(List.of(first, second));

        cache.loadOnStartup();

        assertThat(cache.findByEmail("dup@example.com"), is(Optional.of(first)));
        assertThat(cache.findById("id-2"), is(Optional.of(second)));
        verify(logger).error(contains("Duplicate exempt user email"), org.mockito.ArgumentMatchers.any(Exception.class));
    }

    private ExemptUserDao createUser(final String id, final String email) {
        final var user = new ExemptUserDao();
        user.setId(id);
        user.setEmail(email);
        return user;
    }
}
