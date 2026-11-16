package com.example.grpc.ping.client;

import com.example.grpc.ping.v1.PingRequest;
import com.example.grpc.ping.v1.PingServiceGrpc;
import io.grpc.Grpc;
import io.grpc.InsecureChannelCredentials;
import io.grpc.ManagedChannel;
import io.grpc.StatusRuntimeException;
import java.util.concurrent.TimeUnit;

/** Sends one message to the ping server over a plaintext channel and returns the reply. */
public final class PingClient implements AutoCloseable {

    public static final String DEFAULT_TARGET = "localhost:8080";
    public static final String DEFAULT_MESSAGE = "Ping";

    private static final long CALL_TIMEOUT_SECONDS = 5;

    private final ManagedChannel channel;
    private final PingServiceGrpc.PingServiceBlockingStub stub;

    /** @param target the server address as {@code host:port} */
    public PingClient(String target) {
        this.channel = Grpc.newChannelBuilder(target, InsecureChannelCredentials.create()).build();
        this.stub = PingServiceGrpc.newBlockingStub(channel);
    }

    /**
     * @return the message field of the server's response
     * @throws StatusRuntimeException if the server rejects the message or does not answer within 5 seconds
     */
    public String ping(String message) {
        PingRequest request = PingRequest.newBuilder().setMessage(message).build();
        return stub.withDeadlineAfter(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS).ping(request).getMessage();
    }

    @Override
    public void close() throws InterruptedException {
        channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
    }

    /** Usage: {@code PingClient [host:port] [message]}. */
    public static void main(String[] args) throws InterruptedException {
        String target = args.length > 0 ? args[0] : DEFAULT_TARGET;
        String message = args.length > 1 ? args[1] : DEFAULT_MESSAGE;

        try (PingClient client = new PingClient(target)) {
            System.out.println("request:  {\"message\": \"" + message + "\"}");
            System.out.println("response: {\"message\": \"" + client.ping(message) + "\"}");
        } catch (StatusRuntimeException e) {
            System.err.println("call failed: " + e.getStatus());
            System.exit(1);
        }
    }
}
