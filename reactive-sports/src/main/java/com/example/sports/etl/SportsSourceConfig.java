package com.example.sports.etl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration
class SportsSourceConfig {

    private static final Logger log = LoggerFactory.getLogger(SportsSourceConfig.class);

    /**
     * The source the ETL uses: Wikidata, and the bundled snapshot if the Wikidata call fails. The Wikidata body is
     * decoded as a whole before the first sport is emitted, so a failed call has emitted nothing and the snapshot
     * does not duplicate sports.
     */
    @Bean
    @Primary
    SportsSource sportsSource(WikidataSportsSource wikidata, SnapshotSportsSource snapshot) {
        return () -> wikidata.fetchSports().onErrorResume(error -> {
            log.warn("Wikidata request failed ({}), loading {} instead", error.toString(), SnapshotSportsSource.SNAPSHOT);
            return snapshot.fetchSports();
        });
    }
}
