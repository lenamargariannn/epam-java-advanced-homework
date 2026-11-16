package com.example.sports.etl;

import org.reactivestreams.Subscription;
import reactor.core.publisher.BaseSubscriber;
import reactor.core.publisher.MonoSink;

/**
 * Applies backpressure by hand: requests {@code batchSize} elements, and requests the next batch only after all
 * elements of the current one have arrived. Reports the number of received elements to {@code result} on completion.
 */
final class BatchRequestSubscriber<T> extends BaseSubscriber<T> {

    private final int batchSize;
    private final MonoSink<Long> result;
    private long received;
    private int receivedInBatch;

    BatchRequestSubscriber(int batchSize, MonoSink<Long> result) {
        if (batchSize < 1) {
            throw new IllegalArgumentException("batchSize must be at least 1");
        }
        this.batchSize = batchSize;
        this.result = result;
    }

    @Override
    protected void hookOnSubscribe(Subscription subscription) {
        request(batchSize);
    }

    @Override
    protected void hookOnNext(T value) {
        received++;
        if (++receivedInBatch == batchSize) {
            receivedInBatch = 0;
            request(batchSize);
        }
    }

    @Override
    protected void hookOnComplete() {
        result.success(received);
    }

    @Override
    protected void hookOnError(Throwable error) {
        result.error(error);
    }
}
