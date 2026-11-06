package com.hyrrapp.modules.resumeintelligence.experience.model;

import com.hyrrapp.modules.resumeintelligence.experience.enums.EmploymentType;
import com.hyrrapp.modules.resumeintelligence.experience.enums.LocationType;
import com.hyrrapp.modules.resumeintelligence.experience.enums.RecordCompleteness;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Domain model representing a single discrete extracted employment entry.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExtractedExperienceRecord {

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
    @Builder.Default
    private LocationType locationType = LocationType.UNSPECIFIED;

    @Builder.Default
    private EmploymentType employmentType = EmploymentType.UNSPECIFIED;

    private String description;

    @Builder.Default
    private List<String> responsibilities = new ArrayList<>();

    @Builder.Default
    private List<String> achievements = new ArrayList<>();

    private String sourceSection;
    private int startLine;
    private int endLine;

    @Builder.Default
    private RecordCompleteness completeness = RecordCompleteness.COMPLETE;

    @Builder.Default
    private List<String> warnings = new ArrayList<>();
}

