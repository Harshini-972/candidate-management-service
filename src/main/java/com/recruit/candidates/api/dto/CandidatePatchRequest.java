package com.recruit.candidates.api.dto;

import com.recruit.candidates.domain.CandidateStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Set;

/**
 * Payload for a partial update (PATCH). A {@code null} (or absent) field means "leave unchanged".
 * When {@code skills} is provided it replaces the full skill set.
 */
public record CandidatePatchRequest(
        @Pattern(regexp = ValidationPatterns.NOT_BLANK_IF_PRESENT, message = "must not be blank") @Size(max = 100) String firstName,
        @Pattern(regexp = ValidationPatterns.NOT_BLANK_IF_PRESENT, message = "must not be blank") @Size(max = 100) String lastName,
        @Email @Pattern(regexp = ValidationPatterns.NOT_BLANK_IF_PRESENT, message = "must not be blank") @Size(max = 255) String email,
        @Pattern(regexp = ValidationPatterns.PHONE, message = ValidationPatterns.PHONE_MESSAGE) String phone,
        @Size(max = 100) String location,
        @Size(max = 150) String currentTitle,
        @Size(max = 150) String currentCompany,
        @Min(0) @Max(60) Integer yearsOfExperience,
        CandidateStatus status,
        @Size(max = 50) Set<@Pattern(regexp = ValidationPatterns.NOT_BLANK_IF_PRESENT, message = "must not be blank") @Size(max = 50) String> skills) {
}
