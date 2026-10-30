package com.hyrrapp.modules.recruitment.fairhiring.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recruitment.fairhiring.entity.FairHiringConfiguration;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FairHiringConfigDto {

    private Long id;
    private Long jobId;
    private Long companyId;
    private boolean enabled;
    private List<String> maskedStages;
    private List<String> maskedFields;
    private List<String> unmaskedRoles;
    private boolean evaluationRequiredBeforeReveal;
    private List<String> revealPermittedStages;
    private boolean requireStructuredCriteria;
    private Long version;
    private LocalDateTime updatedAt;

    public static FairHiringConfigDto fromEntity(FairHiringConfiguration entity) {
        if (entity == null) {
            return null;
        }
        return FairHiringConfigDto.builder()
                .id(entity.getId())
                .jobId(entity.getJobId())
                .companyId(entity.getCompanyId())
                .enabled(entity.isEnabled())
                .maskedStages(splitCsv(entity.getMaskedStages()))
                .maskedFields(splitCsv(entity.getMaskedFields()))
                .unmaskedRoles(splitCsv(entity.getUnmaskedRoles()))
                .evaluationRequiredBeforeReveal(entity.isEvaluationRequiredBeforeReveal())
                .revealPermittedStages(splitCsv(entity.getRevealPermittedStages()))
                .requireStructuredCriteria(entity.isRequireStructuredCriteria())
                .version(entity.getVersion())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private static List<String> splitCsv(String csv) {
        if (csv == null || csv.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }
}
