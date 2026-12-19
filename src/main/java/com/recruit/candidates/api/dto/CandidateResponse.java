package com.recruit.candidates.api.dto;

import com.recruit.candidates.domain.CandidateStatus;

import java.time.Instant;
import java.util.List;

public record CandidateResponse(
        Long id,
        String firstName,
        String lastName,
        String email,
        String phone,
        String location,
        String currentTitle,
        String currentCompany,
        Integer yearsOfExperience,
        CandidateStatus status,
        List<String> skills,
        long version,
        Instant createdAt,
        Instant updatedAt) {
}
