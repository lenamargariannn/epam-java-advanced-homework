package com.example.grpc.ping.server;

import io.grpc.Grpc;
import io.grpc.InsecureServerCredentials;
import io.grpc.Server;
import java.io.IOException;
import java.util.concurrent.TimeUnit;

/** A plaintext gRPC server that hosts {@link PingService}. */
public final class PingServer implements AutoCloseable {

    public static final int DEFAULT_PORT = 8080;

    private final Server server;

    /** @param port the port to listen on; 0 picks a free port */
    public PingServer(int port) {
        this.server = Grpc.newServerBuilderForPort(port, InsecureServerCredentials.create())
                .addService(new PingService())
                .build();
    }

    public void start() throws IOException {
        server.start();
    }

    /** The port the server is bound to, which differs from the requested port when that was 0. */
    public int port() {
        return server.getPort();
    }

    public void awaitTermination() throws InterruptedException {
        server.awaitTermination();
    }

    /** Stops accepting calls and waits up to 5 seconds for running calls to finish. */
    @Override
    public void close() throws InterruptedException {
        server.shutdown();
        if (!server.awaitTermination(5, TimeUnit.SECONDS)) {
            server.shutdownNow();
        }
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_PORT;
        PingServer pingServer = new PingServer(port);
        pingServer.start();
        System.out.println("gRPC server listening on port " + pingServer.port());

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                pingServer.close();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }));
        pingServer.awaitTermination();
    }
}
