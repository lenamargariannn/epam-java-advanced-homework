package com.example.sports.etl;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.sports.sport.Sport;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class SnapshotSportsSourceTest {

    @Test
    void readsEverySportFromTheBundledSnapshot() {
        List<String> names = new SnapshotSportsSource(JsonMapper.builder().build())
                .fetchSports()
                .map(Sport::name)
                .collectList()
                .block();

        assertThat(names).hasSize(787).contains("basketball", "table tennis", "association football");
    }
}
