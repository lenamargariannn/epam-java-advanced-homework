package com.example.sports.sport;

import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SportRepository extends ReactiveCrudRepository<Sport, Integer> {

    /**
     * Sports whose name contains the fragment, ignoring case, sorted by name ignoring case. An empty fragment
     * matches every sport. {@code POSITION} treats {@code %} and {@code _} in the fragment as plain characters.
     */
    @Query("""
            SELECT id, name FROM sport
            WHERE POSITION(UPPER(:fragment) IN UPPER(name)) > 0
            ORDER BY UPPER(name), id
            """)
    Flux<Sport> searchByName(String fragment);

    Mono<Boolean> existsByNameIgnoreCase(String name);
}
