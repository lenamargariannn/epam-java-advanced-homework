package com.example.avrokafka;

import com.example.avrokafka.GreetingDecoder.DecodedGreeting;
import io.confluent.kafka.schemaregistry.client.CachedSchemaRegistryClient;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Properties;
import org.apache.avro.Schema;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.errors.WakeupException;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.StringDeserializer;

/**
 * Listens to the topic and prints every Greeting together with the schema id found in payload bytes 1-4.
 * Values are received as raw bytes so that the header can be shown before the Avro body is decoded.
 *
 * <p>Usage: {@code GreetingConsumer [v1|v2]}. With a version, every record is decoded into that schema
 * whatever schema it was written with. Without one, each record is decoded with its own writer schema.
 * Stop with Ctrl-C.
 */
public final class GreetingConsumer {

    private static final int SCHEMA_CACHE_SIZE = 100;

    private GreetingConsumer() {
    }

    public static void main(String[] args) {
        Schema readerSchema = args.length > 0 ? GreetingSchemas.load(args[0]) : null;
        KafkaSettings settings = KafkaSettings.fromEnvironment();

        try (KafkaConsumer<String, byte[]> consumer = new KafkaConsumer<>(consumerProperties(settings));
                GreetingDecoder decoder = new GreetingDecoder(
                        new CachedSchemaRegistryClient(settings.schemaRegistryUrl(), SCHEMA_CACHE_SIZE),
                        settings.schemaRegistryUrl(), readerSchema)) {

            Thread mainThread = Thread.currentThread();
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                consumer.wakeup();
                try {
                    mainThread.join();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }));

            consumer.subscribe(List.of(settings.topic()));
            System.out.printf("listening to %s, reader schema: %s%n",
                    settings.topic(), args.length > 0 ? args[0] : "the writer schema of each record");
            while (true) {
                for (ConsumerRecord<String, byte[]> record : consumer.poll(Duration.ofSeconds(1))) {
                    print(record, decoder.decode(record.topic(), record.value()));
                }
            }
        } catch (WakeupException e) {
            // Ctrl-C: the shutdown hook woke the poll loop up so the consumer can leave the group cleanly.
        }
    }

    private static void print(ConsumerRecord<String, byte[]> record, DecodedGreeting greeting) {
        System.out.printf("offset %d: header bytes [%s], schema id %d (version %d of %s-value), value %s%n",
                record.offset(),
                HexFormat.ofDelimiter(" ").formatHex(record.value(), 0, WireHeader.LENGTH),
                greeting.schemaId(), greeting.schemaVersion(), record.topic(), greeting.value());
    }

    private static Properties consumerProperties(KafkaSettings settings) {
        Properties properties = new Properties();
        properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, settings.bootstrapServers());
        properties.put(ConsumerConfig.GROUP_ID_CONFIG, "greeting-consumer");
        properties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ByteArrayDeserializer.class.getName());
        return properties;
    }
}
