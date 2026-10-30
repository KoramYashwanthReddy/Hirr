package com.hyrrapp.modules.billing.catalog;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class FeatureAudienceConverter implements AttributeConverter<FeatureAudience, String> {

    @Override
    public String convertToDatabaseColumn(FeatureAudience attribute) {
        return attribute != null ? attribute.name() : FeatureAudience.ALL.name();
    }

    @Override
    public FeatureAudience convertToEntityAttribute(String dbData) {
        return FeatureAudience.fromString(dbData);
    }
}

