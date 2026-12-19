package com.recruit.candidates.service;

import com.recruit.candidates.api.dto.CandidatePatchRequest;
import com.recruit.candidates.api.dto.CandidateRequest;
import com.recruit.candidates.api.dto.CandidateResponse;
import com.recruit.candidates.api.dto.CandidateSearchCriteria;
import com.recruit.candidates.api.dto.PageResponse;
import com.recruit.candidates.domain.Candidate;
import com.recruit.candidates.exception.CandidateNotFoundException;
import com.recruit.candidates.exception.DuplicateEmailException;
import com.recruit.candidates.exception.InvalidRequestException;
import com.recruit.candidates.repository.CandidateRepository;
import com.recruit.candidates.repository.CandidateSpecifications;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
@Transactional
public class CandidateService {

    private static final Logger log = LoggerFactory.getLogger(CandidateService.class);

    /** Whitelist of sortable fields: prevents sorting on unindexed/internal columns or collections. */
    static final Set<String> SORTABLE_FIELDS = Set.of(
            "id", "firstName", "lastName", "email", "location", "yearsOfExperience", "status", "createdAt", "updatedAt");

    private final CandidateRepository repository;
    private final CandidateMapper mapper;

    public CandidateService(CandidateRepository repository, CandidateMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    public CandidateResponse create(CandidateRequest request) {
        Candidate candidate = mapper.toNewEntity(request);
        if (repository.existsByEmail(candidate.getEmail())) {
            throw new DuplicateEmailException();
        }
        // saveAndFlush so DB constraint violations surface here and version/timestamps are populated.
        Candidate saved = repository.saveAndFlush(candidate);
        log.info("Created candidate id={}", saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public CandidateResponse get(Long id) {
        return mapper.toResponse(findOrThrow(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<CandidateResponse> search(CandidateSearchCriteria criteria, Pageable pageable) {
        validateSort(pageable.getSort());
        return PageResponse.from(repository
                .findAll(CandidateSpecifications.from(criteria), pageable)
                .map(mapper::toResponse));
    }

    public CandidateResponse update(Long id, CandidateRequest request) {
        Candidate candidate = findOrThrow(id);
        mapper.applyFullUpdate(candidate, request);
        return saveUpdated(candidate);
    }

    public CandidateResponse patch(Long id, CandidatePatchRequest request) {
        Candidate candidate = findOrThrow(id);
        mapper.applyPatch(candidate, request);
        return saveUpdated(candidate);
    }

    public void delete(Long id) {
        Candidate candidate = findOrThrow(id);
        repository.delete(candidate);
        log.info("Deleted candidate id={}", id);
    }

    private CandidateResponse saveUpdated(Candidate candidate) {
        if (repository.existsByEmailAndIdNot(candidate.getEmail(), candidate.getId())) {
            throw new DuplicateEmailException();
        }
        Candidate saved = repository.saveAndFlush(candidate);
        log.info("Updated candidate id={} version={}", saved.getId(), saved.getVersion());
        return mapper.toResponse(saved);
    }

    private Candidate findOrThrow(Long id) {
        return repository.findById(id).orElseThrow(() -> new CandidateNotFoundException(id));
    }

    private static void validateSort(Sort sort) {
        for (Sort.Order order : sort) {
            if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                throw new InvalidRequestException("Cannot sort by '" + order.getProperty()
                        + "'. Allowed: " + SORTABLE_FIELDS.stream().sorted().toList());
            }
        }
    }
}
