package com.hyrrapp.search.eligibility;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Server-governed canonical registry for academic qualifications and field-of-study equivalencies (Module 67).
 * <p>
 * Deterministic resolution of degree titles into standard {@link QualificationLevel} tiers,
 * and explicit, approved field-of-study equivalencies.
 */
@Slf4j
@Component
public class QualificationTaxonomyRegistry {

    private final Map<String, QualificationLevel> degreeLevelMap = new HashMap<>();
    private final Map<String, Set<String>> fieldEquivalencyMap = new HashMap<>();

    private static final Pattern CLEAN_PATTERN = Pattern.compile("[^a-z0-9+#.]+");

    public QualificationTaxonomyRegistry() {
        initDegreeMappings();
        initFieldEquivalencies();
    }

    private void initDegreeMappings() {
        // Doctorate (Rank 6)
        registerDegree(QualificationLevel.DOCTORATE, "phd", "ph.d", "ph.d.", "doctorate", "doctor of philosophy", "dphil", "md", "edd");

        // Masters (Rank 5)
        registerDegree(QualificationLevel.MASTERS,
                "ms", "m.s", "m.s.", "master of science", "mtech", "m.tech", "master of technology",
                "mca", "master of computer applications", "mba", "master of business administration",
                "ma", "m.a", "master of arts", "meng", "m.eng", "master of engineering", "msc", "m.sc");

        // Bachelors (Rank 4)
        registerDegree(QualificationLevel.BACHELORS,
                "bs", "b.s", "b.s.", "bachelor of science", "btech", "b.tech", "bachelor of technology",
                "be", "b.e", "b.e.", "bachelor of engineering", "bca", "bachelor of computer applications",
                "ba", "b.a", "bachelor of arts", "bba", "bachelor of business administration",
                "bcom", "b.com", "bachelor of commerce", "bachelors", "undergraduate");

        // Associates (Rank 3)
        registerDegree(QualificationLevel.ASSOCIATES,
                "aa", "a.a", "as", "a.s", "associate of arts", "associate of science", "associate degree", "associates");

        // Diploma / Vocational (Rank 2)
        registerDegree(QualificationLevel.DIPLOMA,
                "diploma", "polytechnic", "vocational", "higher national diploma", "hnd", "postgraduate diploma", "pgd");

        // High School (Rank 1)
        registerDegree(QualificationLevel.HIGH_SCHOOL,
                "high school", "secondary", "higher secondary", "12th", "10th", "ged", "sslc", "cbse", "icse");
    }

    private void registerDegree(QualificationLevel level, String... variations) {
        for (String var : variations) {
            degreeLevelMap.put(normalize(var), level);
        }
    }

    private void initFieldEquivalencies() {
        // Computer Science equivalency cluster
        Set<String> csCluster = Set.of(
                "computer science",
                "computer engineering",
                "information technology",
                "software engineering",
                "computer science and engineering",
                "information science",
                "computing"
        );
        for (String field : csCluster) {
            fieldEquivalencyMap.put(field, csCluster);
        }

        // Electrical / Electronics cluster
        Set<String> eeCluster = Set.of(
                "electrical engineering",
                "electronics engineering",
                "electronics and communication engineering",
                "electrical and electronics engineering"
        );
        for (String field : eeCluster) {
            fieldEquivalencyMap.put(field, eeCluster);
        }

        // Data Science / Math cluster
        Set<String> dataCluster = Set.of(
                "data science",
                "statistics",
                "applied mathematics",
                "mathematics and computing"
        );
        for (String field : dataCluster) {
            fieldEquivalencyMap.put(field, dataCluster);
        }
    }

    /**
     * Resolves a raw degree string into its canonical {@link QualificationLevel}.
     */
    public QualificationLevel resolveLevel(String rawDegree) {
        if (rawDegree == null || rawDegree.isBlank()) {
            return QualificationLevel.NONE;
        }

        String normalized = normalize(rawDegree);

        // Direct lookup
        QualificationLevel direct = degreeLevelMap.get(normalized);
        if (direct != null) {
            return direct;
        }

        // Substring / token matching
        for (Map.Entry<String, QualificationLevel> entry : degreeLevelMap.entrySet()) {
            if (normalized.contains(entry.getKey())) {
                return entry.getValue();
            }
        }

        return QualificationLevel.OTHER;
    }

    /**
     * Checks if a candidate's field of study matches the required field of study,
     * considering controlled, approved equivalencies if enabled.
     */
    public boolean isFieldMatching(String candidateField, String requiredField, boolean allowEquivalencies) {
        if (requiredField == null || requiredField.isBlank()) {
            return true; // No specific field required
        }
        if (candidateField == null || candidateField.isBlank()) {
            return false;
        }

        String normCand = normalize(candidateField);
        String normReq = normalize(requiredField);

        if (normCand.equals(normReq) || normCand.contains(normReq) || normReq.contains(normCand)) {
            return true;
        }

        if (allowEquivalencies) {
            Set<String> equivalentFields = fieldEquivalencyMap.get(normReq);
            if (equivalentFields != null && equivalentFields.contains(normCand)) {
                return true;
            }
        }

        return false;
    }

    public String normalize(String input) {
        if (input == null) return "";
        return CLEAN_PATTERN.matcher(input.toLowerCase(Locale.ROOT)).replaceAll(" ").trim();
    }
}

