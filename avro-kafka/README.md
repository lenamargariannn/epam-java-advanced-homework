# avro-kafka

Module 2 homework, Avro part: a Kafka producer and a Kafka consumer that exchange Avro messages through a Confluent
Schema Registry.

Needs Java 21 or newer. Built with kafka-clients 4.4.0, Confluent `kafka-avro-serializer` 8.4.1 and Avro 1.12.

| Class | Role |
|---|---|
| `GreetingProducer` | sends one `Greeting`, serialized by `KafkaAvroSerializer` |
| `GreetingConsumer` | listens to the topic and prints the schema id of each record and its decoded value |
| `GreetingDecoder` | reads the schema id from the payload, asks the registry for its version, decodes the Avro body |
| `WireHeader` | the first 5 payload bytes: magic byte `0`, then the schema id as a 4-byte big-endian integer |
| `GreetingSchemas` | loads `greeting-v1.avsc` or `greeting-v2.avsc` from `src/main/resources/avro` |

There are two schemas for the same record. `v1` has one field, `message`. `v2` adds `language` with the default
`"en"`, which keeps it backward compatible with `v1`.

## Build and test

```
./mvnw verify
```

The 9 tests in `GreetingDecoderTest` use the real `KafkaAvroSerializer` with an in-memory registry
(`MockSchemaRegistryClient`), so they run without Kafka. They check the header bytes, that a second schema gets a new
id and version 2, and what a reader schema changes in the decoded record.

## Start Kafka and create the topic

`compose.yaml` starts one Kafka 4.4.0 broker in KRaft mode on `localhost:9092` and a Schema Registry on
`http://localhost:8081`. It needs a Docker-compatible runtime; the run below used Colima.

```
docker compose up -d --wait
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 \
    --create --topic greetings --partitions 1 --replication-factor 1
```

Topic auto-creation is switched off in `compose.yaml`, so the topic has to be created this way.

## Run the consumer and the producer

Consumer, in one terminal. Stop it with Ctrl-C.

```
java -cp target/avro-kafka-0.0.1-SNAPSHOT-all.jar com.example.avrokafka.GreetingConsumer
```

Producer, in another terminal. The arguments are the schema, the message and, for `v2`, the language.

```
java -cp target/avro-kafka-0.0.1-SNAPSHOT-all.jar com.example.avrokafka.GreetingProducer v1 Hello
java -cp target/avro-kafka-0.0.1-SNAPSHOT-all.jar com.example.avrokafka.GreetingProducer v1 "Hello again"
java -cp target/avro-kafka-0.0.1-SNAPSHOT-all.jar com.example.avrokafka.GreetingProducer v2 Barev hy
```

Producer output:

```
sent {"message": "Hello"} with schema v1 to greetings-0@0
sent {"message": "Hello again"} with schema v1 to greetings-0@1
sent {"message": "Barev", "language": "hy"} with schema v2 to greetings-0@2
```

Consumer output:

```
listening to greetings, reader schema: the writer schema of each record
offset 0: header bytes [00 00 00 00 01], schema id 1 (version 1 of greetings-value), value {"message": "Hello"}
offset 1: header bytes [00 00 00 00 01], schema id 1 (version 1 of greetings-value), value {"message": "Hello again"}
offset 2: header bytes [00 00 00 00 02], schema id 2 (version 2 of greetings-value), value {"message": "Barev", "language": "hy"}
```

`KAFKA_BOOTSTRAP_SERVERS`, `SCHEMA_REGISTRY_URL` and `KAFKA_TOPIC` override the defaults `localhost:9092`,
`http://localhost:8081` and `greetings`.

## What changes when the schema changes

The first message written with `v1` registers the schema under the subject `greetings-value` and gets id 1. The second
`v1` message reuses id 1. The first `v2` message registers a second version of the subject and gets id 2. The id is in
bytes 1 to 4 of every payload, after the magic byte.

In the registry, `curl -s localhost:8081/subjects/greetings-value/versions` returns `[1,2]`. Version 1 has id 1 and
holds `greeting-v1.avsc`; version 2 has id 2 and holds `greeting-v2.avsc`
(`curl -s localhost:8081/subjects/greetings-value/versions/2`).

In the raw payloads of the three messages, read with `kafka-console-consumer.sh` and piped to `xxd`:

```
00000000: 0000 0000 010a 4865 6c6c 6f0a 0000 0000  ......Hello.....
00000010: 0116 4865 6c6c 6f20 6167 6169 6e0a 0000  ..Hello again...
00000020: 0000 020a 4261 7265 7604 6879 0a         ....Barev.hy.
```

Each message starts with `00`, then `00 00 00 01` or `00 00 00 02`, then the Avro body. The `0a` between messages is
the newline printed by the console consumer. The body holds no field names, only values, so a reader needs the schema
with that id to decode it.

## Reading with a different schema than the writer's

The consumer takes a reader schema as its argument and decodes every record into it. To read the topic again from the
start, stop the consumer and reset its group:

```
docker compose exec kafka /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server localhost:9092 \
    --group greeting-consumer --topic greetings --reset-offsets --to-earliest --execute
```

With reader schema `v1`, the `language` written by `v2` is dropped:

```
$ java -cp target/avro-kafka-0.0.1-SNAPSHOT-all.jar com.example.avrokafka.GreetingConsumer v1
offset 2: header bytes [00 00 00 00 02], schema id 2 (version 2 of greetings-value), value {"message": "Barev"}
```

With reader schema `v2`, records written with `v1` get the default `language`:

```
$ java -cp target/avro-kafka-0.0.1-SNAPSHOT-all.jar com.example.avrokafka.GreetingConsumer v2
offset 0: header bytes [00 00 00 00 01], schema id 1 (version 1 of greetings-value), value {"message": "Hello", "language": "en"}
```

The header bytes stay the same in both cases, because the id names the schema the record was written with.

## Stop Kafka

```
docker compose down -v
```
