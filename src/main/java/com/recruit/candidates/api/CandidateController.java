package com.recruit.candidates.api;

import com.recruit.candidates.api.dto.CandidatePatchRequest;
import com.recruit.candidates.api.dto.CandidateRequest;
import com.recruit.candidates.api.dto.CandidateResponse;
import com.recruit.candidates.api.dto.CandidateSearchCriteria;
import com.recruit.candidates.api.dto.PageResponse;
import com.recruit.candidates.service.CandidateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/candidates")
@Tag(name = "Candidates", description = "Create, view, update, delete, search and filter candidates")
public class CandidateController {

    private final CandidateService service;

    public CandidateController(CandidateService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Create a candidate")
    public ResponseEntity<CandidateResponse> create(@Valid @RequestBody CandidateRequest request) {
        CandidateResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a candidate by id")
    public CandidateResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @GetMapping
    @Operation(summary = "Search and filter candidates (paginated)",
            description = "Sort with e.g. sort=lastName,asc. Sortable fields: id, firstName, lastName, email, "
                    + "location, yearsOfExperience, status, createdAt, updatedAt. Max page size is 100.")
    public PageResponse<CandidateResponse> search(
            @Valid @ParameterObject CandidateSearchCriteria criteria,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return service.search(criteria, pageable);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace a candidate (full update)")
    public CandidateResponse update(@PathVariable Long id, @Valid @RequestBody CandidateRequest request) {
        return service.update(id, request);
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Partially update a candidate (null/absent fields are left unchanged)")
    public CandidateResponse patch(@PathVariable Long id, @Valid @RequestBody CandidatePatchRequest request) {
        return service.patch(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a candidate")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
