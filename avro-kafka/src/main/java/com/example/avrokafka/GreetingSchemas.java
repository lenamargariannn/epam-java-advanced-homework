package com.example.avrokafka;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import org.apache.avro.Schema;

/** Loads the Greeting schemas bundled under {@code src/main/resources/avro}. */
final class GreetingSchemas {

    private GreetingSchemas() {
    }

    /**
     * @param version {@code v1} (message only) or {@code v2} (message and language)
     * @throws IllegalArgumentException if no schema file exists for the version
     */
    static Schema load(String version) {
        String resource = "/avro/greeting-" + version + ".avsc";
        try (InputStream in = GreetingSchemas.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalArgumentException("unknown schema version \"" + version + "\", expected v1 or v2");
            }
            return new Schema.Parser().parse(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
