package com.example.sports.etl;

import com.example.sports.sport.Sport;
import java.io.InputStream;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads {@code sports-snapshot.json} from the classpath: the result of the Wikidata query from {@code application.yaml},
 * saved on 2026-11-16 (787 sports). The file is read on the bounded elastic scheduler because the read blocks.
 */
@Component
public class SnapshotSportsSource implements SportsSource {

    static final String SNAPSHOT = "sports-snapshot.json";

    private final JsonMapper jsonMapper;
    private final Resource snapshot = new ClassPathResource(SNAPSHOT);

    public SnapshotSportsSource(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    @Override
    public Flux<Sport> fetchSports() {
        return SparqlResponse.toSports(Mono.fromCallable(() -> {
                    try (InputStream in = snapshot.getInputStream()) {
                        return jsonMapper.readValue(in, SparqlResponse.class);
                    }
                })
                .subscribeOn(Schedulers.boundedElastic()));
    }
}
