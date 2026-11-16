package com.example.grpc.ping.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.example.grpc.ping.v1.PingRequest;
import com.example.grpc.ping.v1.PingResponse;
import com.example.grpc.ping.v1.PingServiceGrpc;
import io.grpc.Grpc;
import io.grpc.InsecureChannelCredentials;
import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Calls a real server over a local TCP port, so the proto contract is exercised on the wire. */
class PingServerTest {

    private PingServer server;
    private ManagedChannel channel;
    private PingServiceGrpc.PingServiceBlockingStub stub;

    @BeforeEach
    void startServer() throws Exception {
        server = new PingServer(0);
        server.start();
        channel = Grpc.newChannelBuilder("localhost:" + server.port(), InsecureChannelCredentials.create()).build();
        stub = PingServiceGrpc.newBlockingStub(channel).withDeadlineAfter(5, TimeUnit.SECONDS);
    }

    @AfterEach
    void stopServer() throws Exception {
        channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
        server.close();
    }

    @Test
    void pingIsAnsweredWithPong() {
        PingResponse response = stub.ping(PingRequest.newBuilder().setMessage("Ping").build());

        assertThat(response.getMessage()).isEqualTo("Pong");
    }

    @Test
    void anyOtherMessageIsRejectedAsInvalidArgument() {
        StatusRuntimeException error = catchThrowableOfType(StatusRuntimeException.class,
                () -> stub.ping(PingRequest.newBuilder().setMessage("Hello").build()));

        assertThat(error.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
        assertThat(error.getStatus().getDescription()).contains("Hello");
    }

    @Test
    void emptyMessageIsRejectedAsInvalidArgument() {
        StatusRuntimeException error = catchThrowableOfType(StatusRuntimeException.class,
                () -> stub.ping(PingRequest.getDefaultInstance()));

        assertThat(error.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
    }
}
