package com.example.sports.sport;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

/** Calls the router functions over HTTP with the full application context on in-memory H2. */
@SpringBootTest
@AutoConfigureWebTestClient
@ActiveProfiles("test")
class SportRoutesTest {

    @Autowired
    private WebTestClient client;

    @Autowired
    private SportRepository repository;

    @BeforeEach
    void seed() {
        StepVerifier.create(repository.deleteAll()
                        .thenMany(Flux.just("basketball", "Football", "table tennis")
                                .concatMap(name -> repository.save(Sport.named(name)))))
                .expectNextCount(3)
                .verifyComplete();
    }

    @Test
    void postCreatesASport() {
        client.post().uri("/api/v1/sport/{name}", "volleyball").exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.id").isNumber()
                .jsonPath("$.name").isEqualTo("volleyball");

        StepVerifier.create(repository.existsByNameIgnoreCase("volleyball")).expectNext(true).verifyComplete();
    }

    @Test
    void postAcceptsANameWithSpaces() {
        client.post().uri("/api/v1/sport/{name}", "beach volleyball").exchange()
                .expectStatus().isCreated()
                .expectBody().jsonPath("$.name").isEqualTo("beach volleyball");
    }

    @Test
    void postOfAnExistingNameIsAConflictIgnoringCase() {
        client.post().uri("/api/v1/sport/{name}", "Basketball").exchange()
                .expectStatus().isEqualTo(HttpStatus.CONFLICT)
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.status").isEqualTo(409)
                .jsonPath("$.detail").isEqualTo("sport \"Basketball\" already exists")
                .jsonPath("$.instance").isEqualTo("/api/v1/sport/Basketball");
    }

    @Test
    void postOfABlankNameIsABadRequest() {
        client.post().uri("/api/v1/sport/{name}", "  ").exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.detail").isEqualTo("sport name must not be blank");
    }

    @Test
    void getSearchesByNameIgnoringCase() {
        client.get().uri("/api/v1/sport?q={q}", "BALL").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(2)
                .jsonPath("$[0].name").isEqualTo("basketball")
                .jsonPath("$[1].name").isEqualTo("Football");
    }

    @Test
    void getWithoutAQueryReturnsEverySport() {
        client.get().uri("/api/v1/sport").exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.length()").isEqualTo(3);
    }

    @Test
    void getTreatsLikeWildcardsAsPlainCharacters() {
        client.get().uri("/api/v1/sport?q={q}", "%").exchange()
                .expectStatus().isOk()
                .expectBody().json("[]");
    }

    @Test
    void getWithNoMatchReturnsAnEmptyArray() {
        client.get().uri("/api/v1/sport?q=chess").exchange()
                .expectStatus().isOk()
                .expectBody().json("[]");
    }
}
