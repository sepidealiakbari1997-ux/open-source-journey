package com.pipita.inventory.messaging.exception;

public class PublicationRejectedException extends RuntimeException {

    public PublicationRejectedException(String message) {
        super(message);
    }
}
