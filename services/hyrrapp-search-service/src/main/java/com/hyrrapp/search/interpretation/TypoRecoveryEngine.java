package com.hyrrapp.search.interpretation;

import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Deterministic, conservative typographical recovery engine for HUSP (Module 21).
 *
 * <p>Uses optimal string alignment (Damerau-Levenshtein distance with adjacent transpositions)
 * against a curated recruitment and engineering vocabulary, while strictly protecting short
 * ambiguous terms ({@code c}, {@code go}, {@code java}, {@code sql}, {@code hr}, {@code ui}, {@code qa})
 * and punctuation-bearing technology identifiers ({@code c++}, {@code c#}, {@code .net}, {@code node.js}).
 */
@Component
public class TypoRecoveryEngine {

    /**
     * Short or domain-exact tokens that must NEVER be rewritten as typos even if edit distance is 1.
     */
    private static final Set<String> PROTECTED_EXACT_TOKENS = Set.of(
            "c", "go", "r", "js", "ts", "ai", "ml", "ui", "ux", "qa", "hr", "it", "db", "os", "ci", "cd",
            "vp", "pm", "ba", "bi", "aws", "gcp", "sql", "api", "sdk", "jwt", "sre", "ios", "css", "xml",
            "php", "lua", "git", "vue", "java", "rust", "ruby", "perl", "bash", "html", "json", "yaml",
            "grpc", "rest", "soap", "saas", "paas", "iaas", "apex", "data", "lead", "core", "test", "code",
            "c++", "c#", "f#", ".net", "node.js", "ci/cd", "k8s"
    );

    /**
     * Curated canonical domain terms eligible as typo recovery targets for tokens of length >= 5.
     */
    private static final List<String> CANONICAL_DOMAIN_VOCABULARY = List.of(
            "kubernetes",
            "opensearch",
            "postgresql",
            "springboot",
            "microservices",
            "javascript",
            "typescript",
            "developer",
            "engineer",
            "architect",
            "recruiter",
            "candidate",
            "distributed",
            "hibernate",
            "elasticsearch",
            "bengaluru",
            "hyderabad",
            "application",
            "management",
            "engineering",
            "infrastructure",
            "security",
            "platform",
            "database",
            "backend",
            "frontend",
            "fullstack",
            "python",
            "docker",
            "kafka",
            "principal",
            "senior"
    );

    /**
     * Evaluates the tokens of a {@link NormalizedSearchQuery} and produces bounded {@link TypoRecoveryCandidate}s.
     */
    public List<TypoRecoveryCandidate> recoverTypos(
            NormalizedSearchQuery normalizedQuery,
            int minTokenLength,
            int maxEditDistanceConfig,
            int maxCandidates) {

        if (normalizedQuery == null || !normalizedQuery.isValidSearchable() || maxCandidates <= 0) {
            return List.of();
        }

        List<String> tokens = normalizedQuery.getTokens();
        List<TypoRecoveryCandidate> candidates = new ArrayList<>();

        for (int i = 0; i < tokens.size(); i++) {
            String token = tokens.get(i);
            if (!isEligibleForTypoRecovery(token, minTokenLength)) {
                continue;
            }

            // If token is already a known valid vocabulary word, never rewrite it
            if (CANONICAL_DOMAIN_VOCABULARY.contains(token)) {
                continue;
            }

            int allowedDistance = (token.length() >= 8)
                    ? Math.min(2, Math.max(1, maxEditDistanceConfig))
                    : 1;

            String bestMatch = null;
            int bestDist = Integer.MAX_VALUE;

            for (String target : CANONICAL_DOMAIN_VOCABULARY) {
                // Require matching first character and bounded length difference
                if (token.charAt(0) != target.charAt(0)) {
                    continue;
                }
                if (Math.abs(token.length() - target.length()) > allowedDistance) {
                    continue;
                }

                int dist = damerauLevenshteinDistance(token, target);
                if (dist >= 1 && dist <= allowedDistance && dist < bestDist) {
                    bestDist = dist;
                    bestMatch = target;
                }
            }

            if (bestMatch != null) {
                List<String> phraseTokens = new ArrayList<>(tokens);
                phraseTokens.set(i, bestMatch);
                String recoveredPhrase = String.join(" ", phraseTokens);

                candidates.add(TypoRecoveryCandidate.builder()
                        .originalToken(token)
                        .recoveredTerm(bestMatch)
                        .recoveredQueryPhrase(recoveredPhrase)
                        .editDistance(bestDist)
                        .build());

                if (candidates.size() >= maxCandidates) {
                    break;
                }
            }
        }

        return Collections.unmodifiableList(candidates);
    }

    /**
     * Returns tokens eligible for bounded OpenSearch fuzziness (alphabetic tokens with length >= minTokenLength
     * that are not in the protected short/technical token set).
     */
    public List<String> findFuzzyEligibleTokens(NormalizedSearchQuery normalizedQuery, int minTokenLength) {
        if (normalizedQuery == null || !normalizedQuery.isValidSearchable()) {
            return List.of();
        }
        return normalizedQuery.getTokens().stream()
                .filter(t -> isEligibleForTypoRecovery(t, minTokenLength))
                .toList();
    }

    public boolean isEligibleForTypoRecovery(String token, int minTokenLength) {
        if (token == null || token.length() < Math.max(4, minTokenLength)) {
            return false;
        }
        if (PROTECTED_EXACT_TOKENS.contains(token)) {
            return false;
        }
        // Must consist strictly of letters (no digits or technical symbols like +, #, ., -, /)
        for (int i = 0; i < token.length(); i++) {
            char ch = token.charAt(i);
            if (!Character.isLetter(ch)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Computes Optimal String Alignment (Damerau-Levenshtein distance supporting adjacent transpositions).
     */
    int damerauLevenshteinDistance(String source, String target) {
        int m = source.length();
        int n = target.length();
        int[][] dp = new int[m + 1][n + 1];

        for (int i = 0; i <= m; i++) {
            dp[i][0] = i;
        }
        for (int j = 0; j <= n; j++) {
            dp[0][j] = j;
        }

        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                int cost = (source.charAt(i - 1) == target.charAt(j - 1)) ? 0 : 1;
                dp[i][j] = Math.min(
                        Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                        dp[i - 1][j - 1] + cost
                );
                if (i > 1 && j > 1
                        && source.charAt(i - 1) == target.charAt(j - 2)
                        && source.charAt(i - 2) == target.charAt(j - 1)) {
                    dp[i][j] = Math.min(dp[i][j], dp[i - 2][j - 2] + 1);
                }
            }
        }

        return dp[m][n];
    }
}

