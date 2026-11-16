package com.example.avrokafka;

import io.confluent.kafka.serializers.AbstractKafkaSchemaSerDeConfig;
import io.confluent.kafka.serializers.KafkaAvroSerializer;
import java.util.Properties;
import java.util.concurrent.ExecutionException;
import org.apache.avro.Schema;
import org.apache.avro.generic.GenericData;
import org.apache.avro.generic.GenericRecord;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.serialization.StringSerializer;

/**
 * Sends one Greeting to the topic, serialized with Avro in the Confluent wire format.
 * The serializer registers the schema under {@code <topic>-value} on first use.
 *
 * <p>Usage: {@code GreetingProducer [v1|v2] [message] [language]}. The language is used by v2 only.
 */
public final class GreetingProducer {

    private GreetingProducer() {
    }

    public static void main(String[] args) throws InterruptedException, ExecutionException {
        String schemaVersion = args.length > 0 ? args[0] : "v1";
        String message = args.length > 1 ? args[1] : "Hello";
        String language = args.length > 2 ? args[2] : "en";

        KafkaSettings settings = KafkaSettings.fromEnvironment();
        GenericRecord greeting = greeting(GreetingSchemas.load(schemaVersion), message, language);

        try (KafkaProducer<String, Object> producer = new KafkaProducer<>(producerProperties(settings))) {
            RecordMetadata metadata = producer.send(new ProducerRecord<>(settings.topic(), greeting)).get();
            System.out.printf("sent %s with schema %s to %s-%d@%d%n",
                    greeting, schemaVersion, metadata.topic(), metadata.partition(), metadata.offset());
        }
    }

    static GenericRecord greeting(Schema schema, String message, String language) {
        GenericRecord greeting = new GenericData.Record(schema);
        greeting.put("message", message);
        if (schema.getField("language") != null) {
            greeting.put("language", language);
        }
        return greeting;
    }

    private static Properties producerProperties(KafkaSettings settings) {
        Properties properties = new Properties();
        properties.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, settings.bootstrapServers());
        properties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        properties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, KafkaAvroSerializer.class.getName());
        properties.put(AbstractKafkaSchemaSerDeConfig.SCHEMA_REGISTRY_URL_CONFIG, settings.schemaRegistryUrl());
        properties.put(ProducerConfig.ACKS_CONFIG, "all");
        return properties;
    }
}
