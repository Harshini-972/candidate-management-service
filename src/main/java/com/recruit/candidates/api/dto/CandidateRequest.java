package com.recruit.candidates.api.dto;

import com.recruit.candidates.domain.CandidateStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Set;

/**
 * Payload for creating a candidate (POST) or fully replacing one (PUT).
 * Server-managed fields (id, version, timestamps) are intentionally absent to prevent mass assignment.
 */
public record CandidateRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Email @Size(max = 255) String email,
        @Pattern(regexp = ValidationPatterns.PHONE, message = ValidationPatterns.PHONE_MESSAGE) String phone,
        @Size(max = 100) String location,
        @Size(max = 150) String currentTitle,
        @Size(max = 150) String currentCompany,
        @Min(0) @Max(60) Integer yearsOfExperience,
        @Schema(description = "Defaults to NEW when omitted") CandidateStatus status,
        @Size(max = 50) Set<@NotBlank @Size(max = 50) String> skills) {
}
