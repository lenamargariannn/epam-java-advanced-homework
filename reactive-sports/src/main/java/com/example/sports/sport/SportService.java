package com.example.sports.sport;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class SportService {

    private final SportRepository repository;

    public SportService(SportRepository repository) {
        this.repository = repository;
    }

    /**
     * Saves a sport with the given name, stripped of surrounding spaces.
     *
     * <p>Fails with {@link IllegalArgumentException} for a blank name and with {@link SportAlreadyExistsException}
     * if a sport with the same name exists, ignoring case. The unique constraint on {@code sport.name} covers two
     * requests for the same name that pass the existence check at the same time.
     */
    public Mono<Sport> create(String name) {
        String trimmed = name == null ? "" : name.strip();
        if (trimmed.isEmpty()) {
            return Mono.error(new IllegalArgumentException("sport name must not be blank"));
        }
        return repository.existsByNameIgnoreCase(trimmed)
                .flatMap(exists -> exists
                        ? Mono.<Sport>error(new SportAlreadyExistsException(trimmed))
                        : repository.save(Sport.named(trimmed)))
                .onErrorMap(DataIntegrityViolationException.class, e -> new SportAlreadyExistsException(trimmed));
    }

    /**
     * Sports whose name contains {@code query}, ignoring case, sorted by name ignoring case.
     * A missing or blank query returns every sport.
     */
    public Flux<Sport> search(String query) {
        return repository.searchByName(query == null ? "" : query.strip());
    }
}
