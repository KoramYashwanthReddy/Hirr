package com.hyrrapp.modules.application.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class ApplicationStatusConverter implements AttributeConverter<ApplicationStatus, String> {

    @Override
    public String convertToDatabaseColumn(ApplicationStatus attribute) {
        return attribute != null ? attribute.name() : ApplicationStatus.APPLIED.name();
    }

    @Override
    public ApplicationStatus convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isBlank()) {
            return ApplicationStatus.APPLIED;
        }
        String normalized = dbData.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        for (ApplicationStatus status : ApplicationStatus.values()) {
            if (status.name().equals(normalized)) {
                return status;
            }
        }
        if (normalized.contains("SHORT")) return ApplicationStatus.SHORTLISTED;
        if (normalized.contains("REVIEW") || normalized.contains("SCREEN")) return ApplicationStatus.SCREENING;
        if (normalized.contains("INTERVIEW") || normalized.contains("TECH") || normalized.contains("ROUND")) return ApplicationStatus.INTERVIEW;
        if (normalized.contains("HIRE") || normalized.contains("JOIN") || normalized.contains("ACCEPT")) return ApplicationStatus.HIRED;
        if (normalized.contains("OFFER")) return ApplicationStatus.OFFER;
        if (normalized.contains("REJECT")) return ApplicationStatus.REJECTED;
        if (normalized.contains("WITHDRAW")) return ApplicationStatus.WITHDRAWN;
        return ApplicationStatus.APPLIED;
    }
}
