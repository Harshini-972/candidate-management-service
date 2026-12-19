package com.recruit.candidates.domain;

/**
 * Stage of a candidate in the recruitment pipeline.
 */
public enum CandidateStatus {
    NEW,
    SCREENING,
    INTERVIEWING,
    OFFERED,
    HIRED,
    REJECTED
}
