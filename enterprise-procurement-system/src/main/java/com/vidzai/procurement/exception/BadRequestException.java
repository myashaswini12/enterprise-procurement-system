package com.vidzai.procurement.exception;

/** Thrown when a business rule is broken -> HTTP 400. */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) { super(message); }
}
