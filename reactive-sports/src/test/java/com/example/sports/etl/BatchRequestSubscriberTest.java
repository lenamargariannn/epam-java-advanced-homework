package com.example.sports.etl;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class BatchRequestSubscriberTest {

    private final List<Long> requests = new CopyOnWriteArrayList<>();

    @Test
    void requestsTwentyAtATimeUntilTheSourceCompletes() {
        StepVerifier.create(consume(Flux.range(1, 45)))
                .expectNext(45L)
                .verifyComplete();

        assertThat(requests).containsExactly(20L, 20L, 20L);
    }

    @Test
    void sourceThatEndsOnABatchBoundaryGetsOneMoreRequest() {
        StepVerifier.create(consume(Flux.range(1, 40)))
                .expectNext(40L)
                .verifyComplete();

        assertThat(requests).containsExactly(20L, 20L, 20L);
    }

    @Test
    void emptySourceIsRequestedOnce() {
        StepVerifier.create(consume(Flux.empty()))
                .expectNext(0L)
                .verifyComplete();

        assertThat(requests).containsExactly(20L);
    }

    @Test
    void errorFromTheSourceFailsTheResult() {
        Flux<Integer> failing = Flux.concat(Flux.range(1, 5), Flux.error(new IllegalStateException("boom")));

        StepVerifier.create(consume(failing))
                .expectErrorMessage("boom")
                .verify();
    }

    private Mono<Long> consume(Flux<Integer> source) {
        return Mono.create(sink -> source.doOnRequest(requests::add)
                .subscribe(new BatchRequestSubscriber<>(SportsSetup.BATCH_SIZE, sink)));
    }
}
