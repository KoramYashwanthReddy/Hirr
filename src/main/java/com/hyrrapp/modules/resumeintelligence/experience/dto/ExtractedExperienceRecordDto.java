package com.hyrrapp.modules.resumeintelligence.experience.dto;

import com.hyrrapp.modules.resumeintelligence.experience.enums.EmploymentType;
import com.hyrrapp.modules.resumeintelligence.experience.enums.LocationType;
import com.hyrrapp.modules.resumeintelligence.experience.enums.RecordCompleteness;
import com.hyrrapp.modules.resumeintelligence.experience.model.ExtractedExperienceRecord;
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
public class ExtractedExperienceRecordDto {

    private String recordId;
    private int orderIndex;
    private String companyName;
    private String jobTitle;
    private String rawDateRange;
    private String startDate;
    private String endDate;
    private boolean isCurrent;
    private boolean isDateAmbiguous;
    private String location;
    private LocationType locationType;
    private String locationTypeDisplay;
    private EmploymentType employmentType;
    private String employmentTypeDisplay;
    private String description;

    @Builder.Default
    private List<String> responsibilities = new ArrayList<>();

    @Builder.Default
    private List<String> achievements = new ArrayList<>();

    private String sourceSection;
    private int startLine;
    private int endLine;
    private RecordCompleteness completeness;
    private String completenessDisplay;

    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    public static ExtractedExperienceRecordDto fromModel(ExtractedExperienceRecord record) {
        if (record == null) return null;
        return ExtractedExperienceRecordDto.builder()
                .recordId(record.getRecordId())
                .orderIndex(record.getOrderIndex())
                .companyName(record.getCompanyName())
                .jobTitle(record.getJobTitle())
                .rawDateRange(record.getRawDateRange())
                .startDate(record.getStartDate())
                .endDate(record.getEndDate())
                .isCurrent(record.isCurrent())
                .isDateAmbiguous(record.isDateAmbiguous())
                .location(record.getLocation())
                .locationType(record.getLocationType())
                .locationTypeDisplay(record.getLocationType() != null ? record.getLocationType().getDisplayName() : null)
                .employmentType(record.getEmploymentType())
                .employmentTypeDisplay(record.getEmploymentType() != null ? record.getEmploymentType().getDisplayName() : null)
                .description(record.getDescription())
                .responsibilities(record.getResponsibilities() != null ? new ArrayList<>(record.getResponsibilities()) : new ArrayList<>())
                .achievements(record.getAchievements() != null ? new ArrayList<>(record.getAchievements()) : new ArrayList<>())
                .sourceSection(record.getSourceSection())
                .startLine(record.getStartLine())
                .endLine(record.getEndLine())
                .completeness(record.getCompleteness())
                .completenessDisplay(record.getCompleteness() != null ? record.getCompleteness().getDisplayName() : null)
                .warnings(record.getWarnings() != null ? new ArrayList<>(record.getWarnings()) : new ArrayList<>())
                .build();
    }
}

