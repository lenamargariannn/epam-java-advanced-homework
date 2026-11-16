package com.example.sports.etl;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.sports.sport.Sport;
import com.example.sports.sport.SportRepository;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.r2dbc.test.autoconfigure.DataR2dbcTest;
import org.springframework.test.context.ActiveProfiles;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

/** Runs the ETL against the real repository on in-memory H2, with a fixed list of sports as the source. */
@DataR2dbcTest
@ActiveProfiles("test")
class SportsSetupTest {

    @Autowired
    private SportRepository repository;

    @BeforeEach
    void emptyTheTable() {
        StepVerifier.create(repository.deleteAll()).verifyComplete();
    }

    @Test
    void savesEverySportFromTheSource() {
        List<Sport> sports = IntStream.rangeClosed(1, 45).mapToObj(i -> Sport.named("sport " + i)).toList();

        StepVerifier.create(setup(sports).load()).expectNext(45L).verifyComplete();

        StepVerifier.create(repository.count()).expectNext(45L).verifyComplete();
    }

    @Test
    void skipsNamesThatAlreadyExistIgnoringCase() {
        StepVerifier.create(repository.save(Sport.named("Soccer"))).expectNextCount(1).verifyComplete();
        List<Sport> sports = List.of(Sport.named("soccer"), Sport.named("rugby"), Sport.named("Rugby"));

        StepVerifier.create(setup(sports).load()).expectNext(1L).verifyComplete();

        StepVerifier.create(repository.searchByName("").map(Sport::name))
                .expectNext("rugby", "Soccer")
                .verifyComplete();
    }

    @Test
    void secondRunSavesNothing() {
        List<Sport> sports = List.of(Sport.named("judo"), Sport.named("karate"));
        StepVerifier.create(setup(sports).load()).expectNext(2L).verifyComplete();

        StepVerifier.create(setup(sports).load()).expectNext(0L).verifyComplete();
    }

    private SportsSetup setup(List<Sport> sports) {
        return new SportsSetup(() -> Flux.fromIterable(sports), repository, new EtlProperties(false, null, null));
    }
}
