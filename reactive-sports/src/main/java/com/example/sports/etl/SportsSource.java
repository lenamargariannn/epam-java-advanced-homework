package com.example.sports.etl;

import com.example.sports.sport.Sport;
import reactor.core.publisher.Flux;

/** The extract step of the ETL: a stream of sports that have no id yet. */
@FunctionalInterface
public interface SportsSource {

    Flux<Sport> fetchSports();
}
