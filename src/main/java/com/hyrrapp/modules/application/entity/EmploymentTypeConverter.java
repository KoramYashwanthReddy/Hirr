package com.hyrrapp.modules.application.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class EmploymentTypeConverter implements AttributeConverter<EmploymentType, String> {

    @Override
    public String convertToDatabaseColumn(EmploymentType attribute) {
        return attribute != null ? attribute.name() : EmploymentType.FULL_TIME.name();
    }

    @Override
    public EmploymentType convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isBlank()) {
            return EmploymentType.FULL_TIME;
        }
        String normalized = dbData.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        for (EmploymentType type : EmploymentType.values()) {
            if (type.name().equals(normalized)) {
                return type;
            }
        }
        if (normalized.contains("PART")) return EmploymentType.PART_TIME;
        if (normalized.contains("CONTRACT")) return EmploymentType.CONTRACT;
        if (normalized.contains("INTERN")) return EmploymentType.INTERNSHIP;
        if (normalized.contains("FREELANCE")) return EmploymentType.FREELANCE;
        return EmploymentType.FULL_TIME;
    }
}
