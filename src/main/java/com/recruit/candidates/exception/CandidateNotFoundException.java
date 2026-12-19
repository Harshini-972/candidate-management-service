package com.recruit.candidates.exception;

public class CandidateNotFoundException extends RuntimeException {

    public CandidateNotFoundException(Long id) {
        super("Candidate with id " + id + " was not found");
    }
}
