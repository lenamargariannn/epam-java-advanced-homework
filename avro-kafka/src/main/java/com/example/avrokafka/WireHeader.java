package com.example.avrokafka;

import java.nio.ByteBuffer;

/**
 * The 5-byte prefix that the Confluent serializer writes before the Avro body:
 * byte 0 is the magic byte 0, bytes 1-4 are the schema id as a big-endian int.
 */
record WireHeader(byte magicByte, int schemaId) {

    static final int LENGTH = 5;

    /** @throws IllegalArgumentException if the payload is shorter than 5 bytes or does not start with 0 */
    static WireHeader parse(byte[] payload) {
        if (payload == null || payload.length < LENGTH) {
            throw new IllegalArgumentException("payload is shorter than the " + LENGTH + "-byte header");
        }
        ByteBuffer buffer = ByteBuffer.wrap(payload);
        byte magicByte = buffer.get();
        if (magicByte != 0) {
            throw new IllegalArgumentException("unexpected magic byte " + magicByte + ", expected 0");
        }
        return new WireHeader(magicByte, buffer.getInt());
    }
}
