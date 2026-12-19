package com.recruit.candidates.repository;

import com.recruit.candidates.api.dto.CandidateSearchCriteria;
import com.recruit.candidates.domain.Candidate;
import com.recruit.candidates.util.TextNormalizer;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.Locale;
import java.util.Set;

/**
 * Builds a JPA {@link Specification} from search criteria. Every criterion is optional and
 * all supplied criteria are combined with AND. Values are always bound as parameters
 * (never concatenated into SQL), which prevents SQL injection.
 */
public final class CandidateSpecifications {

    private static final char LIKE_ESCAPE = '\\';

    private CandidateSpecifications() {
    }

    public static Specification<Candidate> from(CandidateSearchCriteria criteria) {
        Specification<Candidate> spec = Specification.where(null);
        if (criteria == null) {
            return spec;
        }
        String keyword = TextNormalizer.trimToNull(criteria.q());
        if (keyword != null) {
            spec = spec.and(keywordMatches(keyword));
        }
        if (criteria.status() != null && !criteria.status().isEmpty()) {
            spec = spec.and((root, query, cb) -> root.get("status").in(criteria.status()));
        }
        Set<String> skills = TextNormalizer.normalizeSkills(criteria.skills());
        if (!skills.isEmpty()) {
            spec = spec.and(hasAllSkills(skills));
        }
        String location = TextNormalizer.trimToNull(criteria.location());
        if (location != null) {
            spec = spec.and((root, query, cb) -> containsIgnoreCase(cb, root.get("location"), location));
        }
        if (criteria.minExperience() != null) {
            spec = spec.and((root, query, cb) ->
                    cb.greaterThanOrEqualTo(root.get("yearsOfExperience"), criteria.minExperience()));
        }
        if (criteria.maxExperience() != null) {
            spec = spec.and((root, query, cb) ->
                    cb.lessThanOrEqualTo(root.get("yearsOfExperience"), criteria.maxExperience()));
        }
        return spec;
    }

    /** Free-text match on name, full name, email, title and company. */
    private static Specification<Candidate> keywordMatches(String keyword) {
        return (root, query, cb) -> {
            Expression<String> fullName = cb.concat(cb.concat(root.get("firstName"), " "), root.get("lastName"));
            return cb.or(
                    containsIgnoreCase(cb, fullName, keyword),
                    containsIgnoreCase(cb, root.get("email"), keyword),
                    containsIgnoreCase(cb, root.get("currentTitle"), keyword),
                    containsIgnoreCase(cb, root.get("currentCompany"), keyword));
        };
    }

    /**
     * Candidate must have every requested skill. Implemented as an IN-subquery with
     * GROUP BY / HAVING COUNT so the outer query has no join (no duplicate rows, cheap count query).
     */
    private static Specification<Candidate> hasAllSkills(Set<String> skills) {
        return (root, query, cb) -> {
            Subquery<Long> subquery = query.subquery(Long.class);
            Root<Candidate> candidate = subquery.from(Candidate.class);
            Join<Candidate, String> skill = candidate.join("skills");
            subquery.select(candidate.get("id"))
                    .where(skill.in(skills))
                    .groupBy(candidate.get("id"))
                    .having(cb.equal(cb.countDistinct(skill), (long) skills.size()));
            return root.get("id").in(subquery);
        };
    }

    private static Predicate containsIgnoreCase(CriteriaBuilder cb, Expression<String> field, String value) {
        String pattern = "%" + escapeLike(value.toLowerCase(Locale.ROOT)) + "%";
        return cb.like(cb.lower(field), pattern, LIKE_ESCAPE);
    }

    /** Escapes LIKE wildcards so user input such as "%" or "_" is matched literally. */
    static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
