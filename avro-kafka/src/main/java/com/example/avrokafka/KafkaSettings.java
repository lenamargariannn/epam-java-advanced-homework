package com.example.avrokafka;

/** Connection settings, read from the environment with defaults that match compose.yaml. */
record KafkaSettings(String bootstrapServers, String schemaRegistryUrl, String topic) {

    static KafkaSettings fromEnvironment() {
        return new KafkaSettings(
                env("KAFKA_BOOTSTRAP_SERVERS", "localhost:9092"),
                env("SCHEMA_REGISTRY_URL", "http://localhost:8081"),
                env("KAFKA_TOPIC", "greetings"));
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
