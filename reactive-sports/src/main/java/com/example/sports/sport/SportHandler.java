package com.example.sports.sport;

import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

/** Handler functions for the routes in {@link SportRouter}. Errors are returned as RFC 9457 problem JSON. */
@Component
public class SportHandler {

    private final SportService service;

    public SportHandler(SportService service) {
        this.service = service;
    }

    /** {@code POST /api/v1/sport/{sportname}}: 201 with the saved sport, 409 if it exists, 400 if the name is blank. */
    public Mono<ServerResponse> create(ServerRequest request) {
        return service.create(request.pathVariable("sportname"))
                .flatMap(sport -> ServerResponse.status(HttpStatus.CREATED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(sport))
                .onErrorResume(SportAlreadyExistsException.class,
                        e -> problem(request, HttpStatus.CONFLICT, e.getMessage()))
                .onErrorResume(IllegalArgumentException.class,
                        e -> problem(request, HttpStatus.BAD_REQUEST, e.getMessage()));
    }

    /** {@code GET /api/v1/sport?q=...}: 200 with the matching sports as a JSON array. */
    public Mono<ServerResponse> search(ServerRequest request) {
        return ServerResponse.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .body(service.search(request.queryParam("q").orElse("")), Sport.class);
    }

    private static Mono<ServerResponse> problem(ServerRequest request, HttpStatus status, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setInstance(URI.create(request.path()));
        return ServerResponse.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).bodyValue(problem);
    }
}
