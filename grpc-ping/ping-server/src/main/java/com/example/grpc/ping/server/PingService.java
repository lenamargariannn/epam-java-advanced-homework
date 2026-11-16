package com.example.grpc.ping.server;

import com.example.grpc.ping.v1.PingRequest;
import com.example.grpc.ping.v1.PingResponse;
import com.example.grpc.ping.v1.PingServiceGrpc;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;

/** Answers "Ping" with "Pong" and rejects every other message with INVALID_ARGUMENT. */
final class PingService extends PingServiceGrpc.PingServiceImplBase {

    static final String PING = "Ping";
    static final String PONG = "Pong";

    @Override
    public void ping(PingRequest request, StreamObserver<PingResponse> responseObserver) {
        if (!PING.equals(request.getMessage())) {
            responseObserver.onError(Status.INVALID_ARGUMENT
                    .withDescription("expected message \"" + PING + "\" but got \"" + request.getMessage() + "\"")
                    .asRuntimeException());
            return;
        }
        responseObserver.onNext(PingResponse.newBuilder().setMessage(PONG).build());
        responseObserver.onCompleted();
    }
}
