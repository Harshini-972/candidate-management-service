package com.recruit.candidates.exception;

/**
 * A client error that is detected by business rules rather than by bean validation.
 */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
