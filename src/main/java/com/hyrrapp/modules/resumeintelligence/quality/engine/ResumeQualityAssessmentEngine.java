package com.hyrrapp.modules.resumeintelligence.quality.engine;

import com.hyrrapp.modules.resumeintelligence.quality.model.ResumeQualityAssessmentContext;
import com.hyrrapp.modules.resumeintelligence.quality.model.ResumeQualityAssessmentProfile;

public interface ResumeQualityAssessmentEngine {

    ResumeQualityAssessmentProfile evaluateQuality(ResumeQualityAssessmentContext context);
}

