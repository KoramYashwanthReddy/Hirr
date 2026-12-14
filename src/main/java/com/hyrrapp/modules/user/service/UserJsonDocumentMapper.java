package com.hyrrapp.modules.user.service;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import org.springframework.stereotype.Component;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/** Maps the former profile value objects to the JSONB sections on users. */
@Component
public class UserJsonDocumentMapper {
    private final ObjectMapper reader;

    public UserJsonDocumentMapper(ObjectMapper objectMapper) {
        this.reader = objectMapper.copy()
                .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    public <T> T read(Object raw, Class<T> type) {
        if (!(raw instanceof Map<?, ?> map)) return null;
        return reader.convertValue(map, type);
    }

    public Map<String, Object> write(Object value, String... excluded) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Field field : value.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || field.isSynthetic() || isExcluded(field.getName(), excluded)) continue;
            try {
                field.setAccessible(true);
                Object raw = field.get(value);
                if (raw instanceof Enum<?> enumeration) raw = enumeration.name();
                else if (raw instanceof LocalDateTime timestamp) raw = timestamp.toString();
                else if (raw instanceof Collection<?> collection) raw = collection.stream()
                        .map(item -> item instanceof Enum<?> enumeration ? enumeration.name() : item).toList();
                String key = field.getName().replaceAll("([a-z0-9])([A-Z])", "$1_$2")
                        .toLowerCase(java.util.Locale.ROOT);
                result.put(key, raw);
            } catch (IllegalAccessException exception) {
                throw new IllegalStateException("Unable to serialize user profile field " + field.getName(), exception);
            }
        }
        return result;
    }

    private boolean isExcluded(String name, String[] excluded) {
        if (name.equals("id") || name.equals("user") || name.equals("userId")) return true;
        for (String field : excluded) if (field.equals(name)) return true;
        return false;
    }
}
