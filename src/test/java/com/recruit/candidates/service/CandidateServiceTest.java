package com.recruit.candidates.service;

import com.recruit.candidates.api.dto.CandidatePatchRequest;
import com.recruit.candidates.api.dto.CandidateRequest;
import com.recruit.candidates.api.dto.CandidateResponse;
import com.recruit.candidates.api.dto.CandidateSearchCriteria;
import com.recruit.candidates.domain.Candidate;
import com.recruit.candidates.domain.CandidateStatus;
import com.recruit.candidates.exception.CandidateNotFoundException;
import com.recruit.candidates.exception.DuplicateEmailException;
import com.recruit.candidates.exception.InvalidRequestException;
import com.recruit.candidates.repository.CandidateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CandidateServiceTest {

    @Mock
    private CandidateRepository repository;

    private CandidateService service;

    @BeforeEach
    void setUp() {
        service = new CandidateService(repository, new CandidateMapper());
    }

    @Test
    void createNormalizesInputAndDefaultsStatusToNew() {
        when(repository.existsByEmail("jane.doe@example.com")).thenReturn(false);
        when(repository.saveAndFlush(any(Candidate.class))).thenAnswer(inv -> inv.getArgument(0));

        CandidateResponse response = service.create(new CandidateRequest(
                "  Jane ", "Doe", "  Jane.Doe@Example.COM ", null, " Berlin ", null, null, 5, null,
                Set.of(" Java", "SPRING", "java ")));

        assertThat(response.firstName()).isEqualTo("Jane");
        assertThat(response.email()).isEqualTo("jane.doe@example.com");
        assertThat(response.location()).isEqualTo("Berlin");
        assertThat(response.status()).isEqualTo(CandidateStatus.NEW);
        assertThat(response.skills()).containsExactly("java", "spring");
    }

    @Test
    void createRejectsDuplicateEmail() {
        when(repository.existsByEmail("jane@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.create(minimalRequest("JANE@example.com")))
                .isInstanceOf(DuplicateEmailException.class);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void getThrowsNotFoundForUnknownId() {
        when(repository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(42L))
                .isInstanceOf(CandidateNotFoundException.class)
                .hasMessageContaining("42");
    }

    @Test
    void updateRejectsEmailOwnedByAnotherCandidate() {
        Candidate existing = existingCandidate();
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.existsByEmailAndIdNot("taken@example.com", existing.getId())).thenReturn(true);

        assertThatThrownBy(() -> service.update(1L, minimalRequest("taken@example.com")))
                .isInstanceOf(DuplicateEmailException.class);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void patchChangesOnlyProvidedFields() {
        Candidate existing = existingCandidate();
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.saveAndFlush(existing)).thenReturn(existing);

        CandidateResponse response = service.patch(1L, new CandidatePatchRequest(
                null, null, null, null, null, "Staff Engineer", null, null, CandidateStatus.INTERVIEWING, null));

        assertThat(response.currentTitle()).isEqualTo("Staff Engineer");
        assertThat(response.status()).isEqualTo(CandidateStatus.INTERVIEWING);
        assertThat(response.firstName()).isEqualTo("Jane");
        assertThat(response.email()).isEqualTo("jane@example.com");
        assertThat(response.skills()).containsExactly("java");
    }

    @Test
    void deleteThrowsNotFoundForUnknownId() {
        when(repository.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(7L)).isInstanceOf(CandidateNotFoundException.class);
        verify(repository, never()).delete(any(Candidate.class));
    }

    @Test
    void searchRejectsUnsupportedSortProperty() {
        CandidateSearchCriteria criteria = new CandidateSearchCriteria(null, null, null, null, null, null);

        assertThatThrownBy(() -> service.search(criteria, PageRequest.of(0, 20, Sort.by("skills"))))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("skills");
        verifyNoInteractions(repository);
    }

    private static CandidateRequest minimalRequest(String email) {
        return new CandidateRequest("Jane", "Doe", email, null, null, null, null, null, null, null);
    }

    private static Candidate existingCandidate() {
        Candidate candidate = new Candidate();
        candidate.setFirstName("Jane");
        candidate.setLastName("Doe");
        candidate.setEmail("jane@example.com");
        candidate.setStatus(CandidateStatus.SCREENING);
        candidate.replaceSkills(Set.of("java"));
        return candidate;
    }
}
