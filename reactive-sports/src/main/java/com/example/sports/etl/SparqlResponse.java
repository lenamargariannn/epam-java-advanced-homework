package com.example.sports.etl;

import com.example.sports.sport.Sport;
import java.util.List;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * The SPARQL JSON result of the sports query:
 * {@code {"results": {"bindings": [{"name": {"value": "..."}}, ...]}}}. Other fields are ignored.
 */
record SparqlResponse(Results results) {

    /** One sport per binding, with the name stripped of surrounding spaces. Blank names are dropped. */
    static Flux<Sport> toSports(Mono<SparqlResponse> response) {
        return response
                .flatMapIterable(body -> body.results().bindings())
                .map(binding -> binding.name().value().strip())
                .filter(name -> !name.isEmpty())
                .map(Sport::named);
    }

    record Results(List<Binding> bindings) {
    }

    record Binding(Value name) {
    }

    record Value(String value) {
    }
}
