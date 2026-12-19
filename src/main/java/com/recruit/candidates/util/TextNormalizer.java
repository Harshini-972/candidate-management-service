package com.recruit.candidates.util;

import java.util.Collection;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Input normalisation shared by the write path and the search path, so that the stored
 * representation and the search representation always agree.
 */
public final class TextNormalizer {

    private TextNormalizer() {
    }

    public static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static String normalizeEmail(String email) {
        String trimmed = trimToNull(email);
        return trimmed == null ? null : trimmed.toLowerCase(Locale.ROOT);
    }

    /** Trims, lower-cases and de-duplicates skills; blank entries are dropped. */
    public static Set<String> normalizeSkills(Collection<String> skills) {
        Set<String> normalized = new TreeSet<>();
        if (skills == null) {
            return normalized;
        }
        skills.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> s.toLowerCase(Locale.ROOT))
                .forEach(normalized::add);
        return normalized;
    }
}
