package uk.gov.companieshouse.presentersapi.cache;

import jakarta.annotation.PostConstruct;
import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import uk.gov.companieshouse.logging.Logger;
import uk.gov.companieshouse.presentersapi.model.dao.ExemptUserDao;
import uk.gov.companieshouse.presentersapi.repository.ExemptUserRepository;

/**
 * Holds the whole exempt user collection in memory and is the only component that reads
 * it from MongoDB. The collection is loaded at startup, where any failure prevents the service
 * from starting, and reloaded on a fixed schedule, where any failure is logged and the data from
 * the last successful load continues to be used.
 */
@Component
public class ExemptUserCache {

    private record Snapshot(Map<String, ExemptUserDao> byEmail,
                            Map<String, ExemptUserDao> byId,
                            Instant loadedAt) {
    }

    private final ExemptUserRepository repository;
    private final Logger logger;
    private final Clock clock;
    private final AtomicReference<Snapshot> snapshot = new AtomicReference<>();

    public ExemptUserCache(final ExemptUserRepository repository, final Logger logger,
                           final Clock clock) {
        this.repository = repository;
        this.logger = logger;
        this.clock = clock;
    }

    /**
     * Loads the exempt user collection when the bean is initialised.
     *
     * @throws RuntimeException if the collection cannot be read, which prevents the service from starting
     */
    @PostConstruct
    public void loadOnStartup() {
        load();
    }

    /**
     * Reloads the exempt user collection on a fixed schedule, configured by
     * {@code exempt-user.cache.refresh-interval-ms} (default 15 minutes). If the reload fails, the failure is
     * logged and the previously loaded data continues to be used.
     */
    @Scheduled(fixedRateString = "${exempt-user.cache.refresh-interval-ms:900000}",
            initialDelayString = "${exempt-user.cache.refresh-interval-ms:900000}")
    public void refresh() {
        try {
            load();
        } catch (final RuntimeException exception) {
            logger.error("Failed to refresh exempt users; continuing to use data loaded at "
                    + snapshot.get().loadedAt(), exception);
        }
    }

    /**
     * Finds an exempt user in the most recently loaded snapshot by exact email match.
     *
     * @param email the email address to look up; may be {@code null}
     * @return the exempt user, or empty if there is no match or the email is {@code null}
     */
    public Optional<ExemptUserDao> findByEmail(final String email) {
        return email == null ? Optional.empty() : Optional.ofNullable(snapshot.get().byEmail().get(email));
    }

    /**
     * Finds an exempt user in the most recently loaded snapshot by record ID.
     *
     * @param id the record ID to look up; may be {@code null}
     * @return the exempt user, or empty if there is no match or the ID is {@code null}
     */
    public Optional<ExemptUserDao> findById(final String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(snapshot.get().byId().get(id));
    }

    /**
     * Reads every exempt user and atomically replaces the held data with an immutable snapshot indexed by email
     * and by ID. Records without an ID or email are omitted from the respective index; where several records share
     * an email, the first loaded is kept and an error is logged.
     */
    private void load() {
        final Map<String, ExemptUserDao> byEmail = new HashMap<>();
        final Map<String, ExemptUserDao> byId = new HashMap<>();
        for (final var user : repository.findAll()) {
            if (user.getId() != null) {
                byId.put(user.getId(), user);
            }
            if (user.getEmail() != null && byEmail.putIfAbsent(user.getEmail(), user) != null) {
                logger.error("Duplicate exempt user email found; using the first record loaded",
                        new IllegalStateException("Duplicate exempt user email for id " + user.getId()));
            }
        }
        snapshot.set(new Snapshot(Map.copyOf(byEmail), Map.copyOf(byId), clock.instant()));
        logger.info("Loaded " + byEmail.size() + " exempt users into memory");
    }
}
