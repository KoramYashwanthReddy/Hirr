package com.hyrrapp.modules.resumeintelligence.provenance.engine;

import com.hyrrapp.modules.resumeintelligence.provenance.model.ProvenanceEvaluationContext;
import com.hyrrapp.modules.resumeintelligence.provenance.model.ResumeProvenanceProfile;

/**
 * Deterministic engine for extraction evidence tracing, character offset mapping,
 * transformation tracking, and confidence scoring.
 */
public interface ResumeExtractionProvenanceEngine {

    ResumeProvenanceProfile evaluateProvenance(ProvenanceEvaluationContext context);
}

