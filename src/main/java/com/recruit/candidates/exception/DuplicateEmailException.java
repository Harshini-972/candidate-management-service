package com.recruit.candidates.exception;

public class DuplicateEmailException extends RuntimeException {

    public DuplicateEmailException() {
        // The email is deliberately not echoed back to avoid leaking PII into logs.
        super("A candidate with this email already exists");
    }
}
