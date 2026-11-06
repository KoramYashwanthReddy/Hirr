package com.hyrrapp.modules.resumeintelligence.qualifications.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.resumeintelligence.qualifications.model.ExtractedLanguageRecord;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ExtractedLanguageRecordDto {

    private String language;
    private String proficiency;
    private String proficiencyDisplay;
    private String rawProficiency;
    private String readingProficiency;
    private String writingProficiency;
    private String speakingProficiency;
    private String listeningProficiency;
    private Boolean isNative;
    private String sourceSection;

    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    public static ExtractedLanguageRecordDto fromModel(ExtractedLanguageRecord model) {
        if (model == null) return null;
        return ExtractedLanguageRecordDto.builder()
                .language(model.getLanguage())
                .proficiency(model.getProficiency() != null ? model.getProficiency().name() : null)
                .proficiencyDisplay(model.getProficiency() != null ? model.getProficiency().getDisplayName() : null)
                .rawProficiency(model.getRawProficiency())
                .readingProficiency(model.getReadingProficiency())
                .writingProficiency(model.getWritingProficiency())
                .speakingProficiency(model.getSpeakingProficiency())
                .listeningProficiency(model.getListeningProficiency())
                .isNative(model.isNative())
                .sourceSection(model.getSourceSection())
                .warnings(model.getWarnings() != null ? model.getWarnings() : new ArrayList<>())
                .build();
    }
}

