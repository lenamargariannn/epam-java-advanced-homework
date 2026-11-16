package com.example.sports.etl;

import com.example.sports.sport.Sport;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;

/** Reads sport names from the SPARQL endpoint configured in {@link EtlProperties}, by default Wikidata. */
@Component
public class WikidataSportsSource implements SportsSource {

    static final String SPARQL_JSON = "application/sparql-results+json";

    private final WebClient webClient;
    private final String query;

    public WikidataSportsSource(WebClient.Builder webClientBuilder, EtlProperties properties) {
        this.webClient = webClientBuilder
                .baseUrl(properties.sourceUrl().toString())
                // Wikidata rejects requests that carry no User-Agent.
                .defaultHeader("User-Agent", "reactive-sports/0.0.1 (Spring WebClient)")
                // About 800 sports are 95 KB of JSON; the default in-memory limit is 256 KB.
                .codecs(codecs -> codecs.defaultCodecs().maxInMemorySize(2 * 1024 * 1024))
                .build();
        this.query = properties.query();
    }

    @Override
    public Flux<Sport> fetchSports() {
        return SparqlResponse.toSports(webClient.get()
                .uri(uri -> uri.queryParam("query", "{query}").build(query))
                .accept(MediaType.parseMediaType(SPARQL_JSON))
                .retrieve()
                .bodyToMono(SparqlResponse.class));
    }
}
