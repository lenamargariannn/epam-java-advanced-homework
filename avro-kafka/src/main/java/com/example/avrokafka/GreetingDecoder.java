package com.example.avrokafka;

import io.confluent.kafka.schemaregistry.ParsedSchema;
import io.confluent.kafka.schemaregistry.client.SchemaRegistryClient;
import io.confluent.kafka.schemaregistry.client.rest.exceptions.RestClientException;
import io.confluent.kafka.serializers.AbstractKafkaSchemaSerDeConfig;
import io.confluent.kafka.serializers.KafkaAvroDeserializer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
import org.apache.avro.Schema;
import org.apache.avro.generic.GenericRecord;

/**
 * Turns a raw Kafka record value into a {@link DecodedGreeting}: reads the schema id from the payload,
 * looks up its version in the registry, and decodes the Avro body.
 */
final class GreetingDecoder implements AutoCloseable {

    private final SchemaRegistryClient registry;
    private final KafkaAvroDeserializer deserializer;
    private final Schema readerSchema;

    /**
     * @param readerSchema the schema to decode into, or null to decode with the schema the record was written with
     */
    GreetingDecoder(SchemaRegistryClient registry, String schemaRegistryUrl, Schema readerSchema) {
        this.registry = registry;
        this.readerSchema = readerSchema;
        this.deserializer = new KafkaAvroDeserializer(registry);
        this.deserializer.configure(
                Map.of(AbstractKafkaSchemaSerDeConfig.SCHEMA_REGISTRY_URL_CONFIG, schemaRegistryUrl), false);
    }

    DecodedGreeting decode(String topic, byte[] payload) {
        WireHeader header = WireHeader.parse(payload);
        Object value = readerSchema == null
                ? deserializer.deserialize(topic, payload)
                : deserializer.deserialize(topic, payload, readerSchema);
        return new DecodedGreeting(header.schemaId(), versionOf(topic, header.schemaId()), (GenericRecord) value);
    }

    /** The version the schema id has under the topic's value subject, {@code <topic>-value}. */
    private int versionOf(String topic, int schemaId) {
        try {
            ParsedSchema writerSchema = registry.getSchemaById(schemaId);
            return registry.getVersion(topic + "-value", writerSchema);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (RestClientException e) {
            throw new IllegalStateException("schema id " + schemaId + " is not registered for topic " + topic, e);
        }
    }

    @Override
    public void close() {
        deserializer.close();
    }

    /**
     * @param schemaId the id read from payload bytes 1-4
     * @param schemaVersion the version of that schema under the topic's value subject
     * @param value the decoded record
     */
    record DecodedGreeting(int schemaId, int schemaVersion, GenericRecord value) {
    }
}
