package com.example.sports.sport;

import static org.springframework.web.reactive.function.server.RouterFunctions.route;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;

@Configuration
public class SportRouter {

    @Bean
    RouterFunction<ServerResponse> sportRoutes(SportHandler handler) {
        return route()
                .POST("/api/v1/sport/{sportname}", handler::create)
                .GET("/api/v1/sport", handler::search)
                .build();
    }
}
