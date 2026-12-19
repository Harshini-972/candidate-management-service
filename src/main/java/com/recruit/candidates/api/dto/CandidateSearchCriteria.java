package com.recruit.candidates.api.dto;

import com.recruit.candidates.domain.CandidateStatus;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Query parameters for searching/filtering candidates. All criteria are optional and combined with AND.
 */
public record CandidateSearchCriteria(
        @Parameter(description = "Free text matched (case-insensitive, contains) against name, email, title and company")
        @Size(max = 100) String q,

        @Parameter(description = "One or more statuses, e.g. status=NEW&status=SCREENING or status=NEW,SCREENING")
        List<CandidateStatus> status,

        @Parameter(description = "Candidate must have ALL of these skills (case-insensitive)")
        @Size(max = 20) List<@NotBlank @Size(max = 50) String> skills,

        @Parameter(description = "Case-insensitive contains match on location")
        @Size(max = 100) String location,

        @Parameter(description = "Minimum years of experience (inclusive)")
        @Min(0) @Max(60) Integer minExperience,

        @Parameter(description = "Maximum years of experience (inclusive)")
        @Min(0) @Max(60) Integer maxExperience) {

    @Schema(hidden = true)
    @AssertTrue(message = "minExperience must be less than or equal to maxExperience")
    public boolean isExperienceRangeValid() {
        return minExperience == null || maxExperience == null || minExperience <= maxExperience;
    }
}
