package com.harshitha.ledger.service;

/** Thrown for events that will never succeed on retry (bad data). They go straight to the DLT. */
public class NonRetryableEventException extends RuntimeException {
    public NonRetryableEventException(String message) { super(message); }
    public NonRetryableEventException(String message, Throwable cause) { super(message, cause); }
}
