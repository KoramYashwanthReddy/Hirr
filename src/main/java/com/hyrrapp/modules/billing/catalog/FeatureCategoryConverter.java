package com.hyrrapp.modules.billing.catalog;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class FeatureCategoryConverter implements AttributeConverter<FeatureCategory, String> {

    @Override
    public String convertToDatabaseColumn(FeatureCategory attribute) {
        return attribute != null ? attribute.name() : FeatureCategory.CORE_PLATFORM.name();
    }

    @Override
    public FeatureCategory convertToEntityAttribute(String dbData) {
        return FeatureCategory.fromString(dbData);
    }
}

