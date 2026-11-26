package com.pipita.inventory.messaging.exception;

public class UnroutableMessageException extends RuntimeException {

    public UnroutableMessageException(String message) {
        super(message);
    }
}
