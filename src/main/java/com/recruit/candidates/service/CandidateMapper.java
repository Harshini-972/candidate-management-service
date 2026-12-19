package com.recruit.candidates.service;

import com.recruit.candidates.api.dto.CandidatePatchRequest;
import com.recruit.candidates.api.dto.CandidateRequest;
import com.recruit.candidates.api.dto.CandidateResponse;
import com.recruit.candidates.domain.Candidate;
import com.recruit.candidates.domain.CandidateStatus;
import com.recruit.candidates.util.TextNormalizer;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Maps between API DTOs and the JPA entity, applying input normalisation on the way in.
 */
@Component
public class CandidateMapper {

    public Candidate toNewEntity(CandidateRequest request) {
        Candidate candidate = new Candidate();
        applyFullUpdate(candidate, request);
        return candidate;
    }

    /** PUT semantics: every field is overwritten, omitted optional fields are cleared. */
    public void applyFullUpdate(Candidate candidate, CandidateRequest request) {
        candidate.setFirstName(TextNormalizer.trimToNull(request.firstName()));
        candidate.setLastName(TextNormalizer.trimToNull(request.lastName()));
        candidate.setEmail(TextNormalizer.normalizeEmail(request.email()));
        candidate.setPhone(TextNormalizer.trimToNull(request.phone()));
        candidate.setLocation(TextNormalizer.trimToNull(request.location()));
        candidate.setCurrentTitle(TextNormalizer.trimToNull(request.currentTitle()));
        candidate.setCurrentCompany(TextNormalizer.trimToNull(request.currentCompany()));
        candidate.setYearsOfExperience(request.yearsOfExperience());
        candidate.setStatus(request.status() != null ? request.status() : CandidateStatus.NEW);
        candidate.replaceSkills(TextNormalizer.normalizeSkills(request.skills()));
    }

    /** PATCH semantics: only non-null fields are applied. */
    public void applyPatch(Candidate candidate, CandidatePatchRequest patch) {
        if (patch.firstName() != null) {
            candidate.setFirstName(patch.firstName().trim());
        }
        if (patch.lastName() != null) {
            candidate.setLastName(patch.lastName().trim());
        }
        if (patch.email() != null) {
            candidate.setEmail(TextNormalizer.normalizeEmail(patch.email()));
        }
        if (patch.phone() != null) {
            candidate.setPhone(TextNormalizer.trimToNull(patch.phone()));
        }
        if (patch.location() != null) {
            candidate.setLocation(TextNormalizer.trimToNull(patch.location()));
        }
        if (patch.currentTitle() != null) {
            candidate.setCurrentTitle(TextNormalizer.trimToNull(patch.currentTitle()));
        }
        if (patch.currentCompany() != null) {
            candidate.setCurrentCompany(TextNormalizer.trimToNull(patch.currentCompany()));
        }
        if (patch.yearsOfExperience() != null) {
            candidate.setYearsOfExperience(patch.yearsOfExperience());
        }
        if (patch.status() != null) {
            candidate.setStatus(patch.status());
        }
        if (patch.skills() != null) {
            candidate.replaceSkills(TextNormalizer.normalizeSkills(patch.skills()));
        }
    }

    public CandidateResponse toResponse(Candidate candidate) {
        return new CandidateResponse(
                candidate.getId(),
                candidate.getFirstName(),
                candidate.getLastName(),
                candidate.getEmail(),
                candidate.getPhone(),
                candidate.getLocation(),
                candidate.getCurrentTitle(),
                candidate.getCurrentCompany(),
                candidate.getYearsOfExperience(),
                candidate.getStatus(),
                List.copyOf(TextNormalizer.normalizeSkills(candidate.getSkills())),
                candidate.getVersion(),
                candidate.getCreatedAt(),
                candidate.getUpdatedAt());
    }
}
