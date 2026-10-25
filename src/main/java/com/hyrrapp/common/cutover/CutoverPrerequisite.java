package com.hyrrapp.common.cutover;

import java.util.Objects;

/**
 * Encapsulates a single mandatory or optional prerequisite for production cutover.
 */
public record CutoverPrerequisite(
        String name,
        boolean satisfied,
        boolean mandatory,
        String evidenceOrReason
) {
    public CutoverPrerequisite {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(evidenceOrReason, "evidenceOrReason must not be null");
    }

    public static CutoverPrerequisite mandatory(String name, boolean satisfied, String evidenceOrReason) {
        return new CutoverPrerequisite(name, satisfied, true, evidenceOrReason);
    }

    public static CutoverPrerequisite optional(String name, boolean satisfied, String evidenceOrReason) {
        return new CutoverPrerequisite(name, satisfied, false, evidenceOrReason);
    }
}
