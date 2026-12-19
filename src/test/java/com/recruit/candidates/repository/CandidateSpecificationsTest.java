package com.recruit.candidates.repository;

import com.recruit.candidates.api.dto.CandidateSearchCriteria;
import com.recruit.candidates.domain.Candidate;
import com.recruit.candidates.domain.CandidateStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the real Flyway schema and the generated SQL for every filter against H2.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class CandidateSpecificationsTest {

    @Autowired
    private CandidateRepository repository;

    @BeforeEach
    void seed() {
        repository.deleteAll();
        repository.saveAll(List.of(
                candidate("Alice", "Smith", "alice@example.com", "Berlin", "Backend Engineer", "Acme",
                        6, CandidateStatus.NEW, "java", "spring", "sql"),
                candidate("Bob", "Jones", "bob@example.com", "Munich", "Frontend Developer", "Globex",
                        2, CandidateStatus.SCREENING, "javascript", "react"),
                candidate("Carol", "Smith-Lee", "carol@example.com", "Berlin", "Data Engineer", "Initech",
                        9, CandidateStatus.INTERVIEWING, "python", "sql", "spark"),
                candidate("Dan", "Brown", "dan_100%@example.com", "Remote", "Java Developer", "Acme",
                        1, CandidateStatus.REJECTED, "java")));
    }

    @Test
    void emptyCriteriaReturnsEverything() {
        assertThat(search(criteria(null, null, null, null, null, null))).hasSize(4);
    }

    @Test
    void keywordMatchesNameEmailTitleAndCompanyCaseInsensitively() {
        assertThat(search(criteria("SMITH", null, null, null, null, null))).containsExactly("Alice", "Carol");
        assertThat(search(criteria("alice smith", null, null, null, null, null))).containsExactly("Alice");
        assertThat(search(criteria("globex", null, null, null, null, null))).containsExactly("Bob");
        assertThat(search(criteria("engineer", null, null, null, null, null))).containsExactly("Alice", "Carol");
    }

    @Test
    void likeWildcardsInKeywordAreMatchedLiterally() {
        assertThat(search(criteria("%", null, null, null, null, null))).containsExactly("Dan");
        assertThat(search(criteria("_", null, null, null, null, null))).containsExactly("Dan");
    }

    @Test
    void statusFilterAcceptsMultipleValues() {
        assertThat(search(criteria(null, List.of(CandidateStatus.NEW, CandidateStatus.REJECTED), null, null, null, null)))
                .containsExactly("Alice", "Dan");
    }

    @Test
    void skillsFilterRequiresAllSkillsAndIgnoresCase() {
        assertThat(search(criteria(null, null, List.of("SQL"), null, null, null))).containsExactly("Alice", "Carol");
        assertThat(search(criteria(null, null, List.of("java", "sql"), null, null, null))).containsExactly("Alice");
        assertThat(search(criteria(null, null, List.of("java", "react"), null, null, null))).isEmpty();
    }

    @Test
    void experienceRangeIsInclusive() {
        assertThat(search(criteria(null, null, null, null, 2, 6))).containsExactly("Alice", "Bob");
    }

    @Test
    void criteriaAreCombinedWithAnd() {
        assertThat(search(criteria("smith", null, List.of("sql"), "berlin", 7, null))).containsExactly("Carol");
    }

    @Test
    void skillsFilterDoesNotDuplicateRowsOrBreakPaginationTotals() {
        Page<Candidate> page = repository.findAll(
                CandidateSpecifications.from(criteria(null, null, List.of("sql"), null, null, null)),
                PageRequest.of(0, 1, Sort.by("firstName")));

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent()).extracting(Candidate::getFirstName).containsExactly("Alice");
    }

    private List<String> search(CandidateSearchCriteria criteria) {
        return repository.findAll(CandidateSpecifications.from(criteria), Sort.by("firstName")).stream()
                .map(Candidate::getFirstName)
                .toList();
    }

    private static CandidateSearchCriteria criteria(String q, List<CandidateStatus> status, List<String> skills,
                                                    String location, Integer min, Integer max) {
        return new CandidateSearchCriteria(q, status, skills, location, min, max);
    }

    private static Candidate candidate(String first, String last, String email, String location, String title,
                                       String company, int years, CandidateStatus status, String... skills) {
        Candidate c = new Candidate();
        c.setFirstName(first);
        c.setLastName(last);
        c.setEmail(email);
        c.setLocation(location);
        c.setCurrentTitle(title);
        c.setCurrentCompany(company);
        c.setYearsOfExperience(years);
        c.setStatus(status);
        c.replaceSkills(Set.of(skills));
        return c;
    }
}
