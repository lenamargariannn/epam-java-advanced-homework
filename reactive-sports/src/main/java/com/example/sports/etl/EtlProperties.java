package com.example.sports.etl;

import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param enabled whether {@link SportsSetup} loads sports when the application is ready
 * @param sourceUrl the SPARQL endpoint to query
 * @param query a SPARQL query that selects one variable, {@code ?name}
 */
@ConfigurationProperties("sports.etl")
public record EtlProperties(boolean enabled, URI sourceUrl, String query) {
}
