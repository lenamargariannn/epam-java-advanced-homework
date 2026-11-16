package com.example.sports.etl;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.sports.sport.Sport;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

class SportsSourceConfigTest {

    private final WikidataSportsSource wikidata = mock(WikidataSportsSource.class);
    private final SnapshotSportsSource snapshot = mock(SnapshotSportsSource.class);
    private final SportsSource source = new SportsSourceConfig().sportsSource(wikidata, snapshot);

    @Test
    void usesWikidataWhenTheCallSucceeds() {
        when(wikidata.fetchSports()).thenReturn(Flux.just(Sport.named("judo")));
        when(snapshot.fetchSports()).thenReturn(Flux.just(Sport.named("from snapshot")));

        StepVerifier.create(source.fetchSports()).expectNext(Sport.named("judo")).verifyComplete();
    }

    @Test
    void fallsBackToTheSnapshotWhenWikidataFails() {
        when(wikidata.fetchSports()).thenReturn(Flux.error(
                WebClientResponseException.create(HttpStatus.TOO_MANY_REQUESTS.value(), "Too Many Requests", null, null, null)));
        when(snapshot.fetchSports()).thenReturn(Flux.just(Sport.named("from snapshot")));

        StepVerifier.create(source.fetchSports()).expectNext(Sport.named("from snapshot")).verifyComplete();
    }
}
