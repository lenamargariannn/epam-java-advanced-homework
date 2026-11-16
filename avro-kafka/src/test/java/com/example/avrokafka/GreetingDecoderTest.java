package com.example.avrokafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.avrokafka.GreetingDecoder.DecodedGreeting;
import io.confluent.kafka.schemaregistry.client.MockSchemaRegistryClient;
import io.confluent.kafka.schemaregistry.client.SchemaRegistryClient;
import io.confluent.kafka.serializers.AbstractKafkaSchemaSerDeConfig;
import io.confluent.kafka.serializers.KafkaAvroSerializer;
import java.util.Map;
import org.apache.avro.Schema;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Serializes with the real Confluent serializer against an in-memory schema registry,
 * so the payload bytes are the same as the ones a producer puts on the topic.
 */
class GreetingDecoderTest {

    private static final String TOPIC = "greetings";
    private static final String REGISTRY_URL = "mock://greeting-decoder-test";

    private static final Schema V1 = GreetingSchemas.load("v1");
    private static final Schema V2 = GreetingSchemas.load("v2");

    private SchemaRegistryClient registry;
    private KafkaAvroSerializer serializer;

    @BeforeEach
    void createSerializer() {
        registry = new MockSchemaRegistryClient();
        serializer = new KafkaAvroSerializer(registry);
        serializer.configure(Map.of(AbstractKafkaSchemaSerDeConfig.SCHEMA_REGISTRY_URL_CONFIG, REGISTRY_URL), false);
    }

    @AfterEach
    void closeSerializer() {
        serializer.close();
    }

    @Test
    void payloadStartsWithMagicByteAndRegisteredSchemaId() throws Exception {
        byte[] payload = serialize(V1, "Hello", null);

        WireHeader header = WireHeader.parse(payload);

        assertThat(header.magicByte()).isZero();
        assertThat(registry.getSchemaById(header.schemaId()).rawSchema()).isEqualTo(V1);
    }

    @Test
    void secondSchemaGetsANewIdAndTheNextSubjectVersion() {
        try (GreetingDecoder decoder = decoder(null)) {
            DecodedGreeting first = decoder.decode(TOPIC, serialize(V1, "Hello", null));
            DecodedGreeting second = decoder.decode(TOPIC, serialize(V2, "Barev", "hy"));

            assertThat(first.schemaVersion()).isEqualTo(1);
            assertThat(second.schemaVersion()).isEqualTo(2);
            assertThat(second.schemaId()).isNotEqualTo(first.schemaId());
        }
    }

    @Test
    void sameSchemaKeepsItsIdAcrossMessages() {
        int firstId = WireHeader.parse(serialize(V1, "Hello", null)).schemaId();
        int secondId = WireHeader.parse(serialize(V1, "Hello again", null)).schemaId();

        assertThat(secondId).isEqualTo(firstId);
    }

    @Test
    void withoutAReaderSchemaTheWriterSchemaIsUsed() {
        try (GreetingDecoder decoder = decoder(null)) {
            DecodedGreeting greeting = decoder.decode(TOPIC, serialize(V2, "Barev", "hy"));

            assertThat(greeting.value().getSchema()).isEqualTo(V2);
            assertThat(greeting.value().get("message")).hasToString("Barev");
            assertThat(greeting.value().get("language")).hasToString("hy");
        }
    }

    @Test
    void v1ReaderDropsTheFieldAddedInV2() {
        try (GreetingDecoder decoder = decoder(V1)) {
            DecodedGreeting greeting = decoder.decode(TOPIC, serialize(V2, "Barev", "hy"));

            assertThat(greeting.value().getSchema()).isEqualTo(V1);
            assertThat(greeting.value().get("message")).hasToString("Barev");
            assertThat(greeting.value().hasField("language")).isFalse();
        }
    }

    @Test
    void v2ReaderFillsTheMissingFieldWithItsDefault() {
        try (GreetingDecoder decoder = decoder(V2)) {
            DecodedGreeting greeting = decoder.decode(TOPIC, serialize(V1, "Hello", null));

            assertThat(greeting.value().getSchema()).isEqualTo(V2);
            assertThat(greeting.value().get("message")).hasToString("Hello");
            assertThat(greeting.value().get("language")).hasToString("en");
        }
    }

    @Test
    void payloadWithoutTheMagicByteIsRejected() {
        assertThatThrownBy(() -> WireHeader.parse(new byte[] {1, 0, 0, 0, 1, 10}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("magic byte");
    }

    @Test
    void payloadShorterThanTheHeaderIsRejected() {
        assertThatThrownBy(() -> WireHeader.parse(new byte[] {0, 0, 0}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("shorter");
    }

    @Test
    void unknownSchemaVersionIsRejected() {
        assertThatThrownBy(() -> GreetingSchemas.load("v9"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("v9");
    }

    private byte[] serialize(Schema schema, String message, String language) {
        return serializer.serialize(TOPIC, GreetingProducer.greeting(schema, message, language));
    }

    private GreetingDecoder decoder(Schema readerSchema) {
        return new GreetingDecoder(registry, REGISTRY_URL, readerSchema);
    }
}
