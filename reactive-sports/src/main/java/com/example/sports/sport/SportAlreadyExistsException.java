package com.example.sports.sport;

public class SportAlreadyExistsException extends RuntimeException {

    public SportAlreadyExistsException(String name) {
        super("sport \"" + name + "\" already exists");
    }
}
