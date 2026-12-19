package com.recruit.candidates.api.dto;

final class ValidationPatterns {

    static final String PHONE = "^\\+?[0-9 ()\\-]{7,20}$";
    static final String PHONE_MESSAGE = "must be 7-20 characters: digits, spaces, '(', ')', '-' and an optional leading '+'";

    /** Matches any string containing at least one non-whitespace character; null is allowed by @Pattern. */
    static final String NOT_BLANK_IF_PRESENT = ".*\\S.*";

    private ValidationPatterns() {
    }
}
