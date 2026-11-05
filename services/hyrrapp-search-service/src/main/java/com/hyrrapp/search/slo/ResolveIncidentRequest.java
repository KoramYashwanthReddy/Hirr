package com.hyrrapp.search.slo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload for resolving an active search incident (Module 55).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolveIncidentRequest {
    private String resolutionNotes;
    private String confirmedRootCause;
    private boolean postMortemRequired;
}

