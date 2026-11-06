package com.hyrrapp.modules.resumeintelligence.qualifications.model;

import com.hyrrapp.modules.resumeintelligence.qualifications.enums.LanguageProficiency;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministically extracted natural language proficiency record.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExtractedLanguageRecord {

    private String language;
    private LanguageProficiency proficiency;
    private String rawProficiency;
    private String readingProficiency;
    private String writingProficiency;
    private String speakingProficiency;
    private String listeningProficiency;
    private boolean isNative;
    private String sourceSection;

    @Builder.Default
    private List<String> warnings = new ArrayList<>();
}

