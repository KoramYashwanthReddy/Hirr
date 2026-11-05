package com.hyrrapp.search.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Typed filter criterion within a Unified Search API request.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchFilterCriterion {

    /**
     * Target filter field name (validated against SearchEntityRegistry allowlist).
     */
    private String field;

    /**
     * Filter comparison operator (default: EQ). Allowed values: EQ, IN, GTE, LTE.
     */
    @Builder.Default
    private String operator = "EQ";

    /**
     * Scalar or flat list of scalar values. Arbitrary nested JSON objects are rejected.
     */
    private Object value;

    @JsonIgnore
    @Builder.Default
    private Map<String, Object> unknownFields = new LinkedHashMap<>();

    @JsonAnySetter
    public void captureUnknownField(String key, Object val) {
        if (unknownFields == null) {
            unknownFields = new LinkedHashMap<>();
        }
        unknownFields.put(key, val);
    }
}

