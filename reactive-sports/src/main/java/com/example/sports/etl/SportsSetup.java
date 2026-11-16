package com.example.sports.etl;

import com.example.sports.sport.Sport;
import com.example.sports.sport.SportRepository;
import java.util.logging.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.SignalType;

/**
 * The ETL: reads sports from a {@link SportsSource} and saves those whose name is not stored yet.
 *
 * <p>The saved sports are consumed by a {@link BatchRequestSubscriber}, which requests {@value #BATCH_SIZE} at a time.
 * The {@code log} operator in front of it writes each {@code request(20)} and {@code onNext(...)} under the logger
 * {@code sports.etl}.
 */
@Component
public class SportsSetup {

    static final int BATCH_SIZE = 20;

    private static final Logger log = LoggerFactory.getLogger(SportsSetup.class);

    private final SportsSource source;
    private final SportRepository repository;
    private final EtlProperties properties;

    public SportsSetup(SportsSource source, SportRepository repository, EtlProperties properties) {
        this.source = source;
        this.repository = repository;
        this.properties = properties;
    }

    /** Starts the load when the application is ready, without holding up startup. */
    @EventListener(ApplicationReadyEvent.class)
    public void loadOnStartup() {
        if (!properties.enabled()) {
            log.info("ETL disabled by sports.etl.enabled=false");
            return;
        }
        load().subscribe(
                saved -> log.info("ETL finished: {} new sports saved", saved),
                error -> log.error("ETL failed", error));
    }

    /** @return the number of sports saved; sports whose name already exists are skipped */
    public Mono<Long> load() {
        Flux<Sport> saved = source.fetchSports()
                .concatMap(this::saveIfAbsent)
                .log("sports.etl", Level.INFO, SignalType.REQUEST, SignalType.ON_NEXT, SignalType.ON_COMPLETE,
                        SignalType.ON_ERROR);
        return Mono.create(sink -> {
            BatchRequestSubscriber<Sport> subscriber = new BatchRequestSubscriber<>(BATCH_SIZE, sink);
            sink.onDispose(subscriber);
            saved.subscribe(subscriber);
        });
    }

    private Mono<Sport> saveIfAbsent(Sport sport) {
        return repository.existsByNameIgnoreCase(sport.name())
                .filter(exists -> !exists)
                .flatMap(absent -> repository.save(sport))
                // Two names that differ only in case can both pass the check before either is saved.
                .onErrorResume(DataIntegrityViolationException.class, e -> Mono.empty());
    }
}
