package com.example.sports.etl;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.sports.sport.Sport;
import java.net.URI;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** Replaces the HTTP call with a fixed SPARQL JSON response, so the parsing runs without network access. */
class WikidataSportsSourceTest {

    private static final String RESPONSE = """
            {
              "head": {"vars": ["name"]},
              "results": {"bindings": [
                {"name": {"xml:lang": "en", "type": "literal", "value": "basketball"}},
                {"name": {"xml:lang": "en", "type": "literal", "value": "  table tennis "}},
                {"name": {"xml:lang": "en", "type": "literal", "value": "   "}},
                {"name": {"xml:lang": "en", "type": "literal", "value": "volleyball"}}
              ]}
            }
            """;

    private final AtomicReference<ClientRequest> sentRequest = new AtomicReference<>();

    @Test
    void parsesEveryBindingIntoASportWithoutId() {
        StepVerifier.create(source().fetchSports())
                .expectNext(Sport.named("basketball"), Sport.named("table tennis"), Sport.named("volleyball"))
                .verifyComplete();
    }

    @Test
    void sendsTheConfiguredQueryAsAQueryParameter() {
        source().fetchSports().then().block();

        ClientRequest request = sentRequest.get();
        assertThat(request.url().getHost()).isEqualTo("query.example");
        assertThat(request.url().getQuery()).isEqualTo("query=SELECT ?name WHERE {}");
        assertThat(request.headers().getFirst(HttpHeaders.ACCEPT)).isEqualTo(WikidataSportsSource.SPARQL_JSON);
        assertThat(request.headers().getFirst(HttpHeaders.USER_AGENT)).startsWith("reactive-sports/");
    }

    private WikidataSportsSource source() {
        WebClient.Builder builder = WebClient.builder().exchangeFunction(request -> {
            sentRequest.set(request);
            return Mono.just(ClientResponse.create(HttpStatus.OK)
                    .header(HttpHeaders.CONTENT_TYPE, WikidataSportsSource.SPARQL_JSON)
                    .body(RESPONSE)
                    .build());
        });
        EtlProperties properties =
                new EtlProperties(true, URI.create("https://query.example/sparql"), "SELECT ?name WHERE {}");
        return new WikidataSportsSource(builder, properties);
    }
}
