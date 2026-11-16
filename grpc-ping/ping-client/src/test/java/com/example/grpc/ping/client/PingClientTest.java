package com.example.grpc.ping.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.example.grpc.ping.server.PingServer;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PingClientTest {

    private PingServer server;
    private PingClient client;

    @BeforeEach
    void startServerAndClient() throws Exception {
        server = new PingServer(0);
        server.start();
        client = new PingClient("localhost:" + server.port());
    }

    @AfterEach
    void stopServerAndClient() throws Exception {
        client.close();
        server.close();
    }

    @Test
    void pingReturnsThePongSentByTheServer() {
        assertThat(client.ping("Ping")).isEqualTo("Pong");
    }

    @Test
    void serverRejectionSurfacesAsStatusRuntimeException() {
        StatusRuntimeException error =
                catchThrowableOfType(StatusRuntimeException.class, () -> client.ping("Hello"));

        assertThat(error.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
    }

    @Test
    void callToAStoppedServerFailsAsUnavailable() throws Exception {
        server.close();

        StatusRuntimeException error =
                catchThrowableOfType(StatusRuntimeException.class, () -> client.ping("Ping"));

        assertThat(error.getStatus().getCode()).isEqualTo(Status.Code.UNAVAILABLE);
    }
}
