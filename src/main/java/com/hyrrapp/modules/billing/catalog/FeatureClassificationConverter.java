package com.hyrrapp.modules.billing.catalog;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class FeatureClassificationConverter implements AttributeConverter<FeatureClassification, String> {

    @Override
    public String convertToDatabaseColumn(FeatureClassification attribute) {
        return attribute != null ? attribute.name() : FeatureClassification.SUBSCRIPTION_CONTROLLED.name();
    }

    @Override
    public FeatureClassification convertToEntityAttribute(String dbData) {
        return FeatureClassification.fromString(dbData);
    }
}

