package com.hyrrapp.modules.support.queue.dto;

public class RuleConditionDto {
    private String field; // category, subcategory, priority, severity, customerImpact, companyId, channel
    private String operator; // EQUALS, NOT_EQUALS, IN, NOT_IN, EXISTS, IS_NULL
    private String value;

    public RuleConditionDto() {}

    public RuleConditionDto(String field, String operator, String value) {
        this.field = field;
        this.operator = operator;
        this.value = value;
    }

    public String getField() { return field; }
    public void setField(String field) { this.field = field; }

    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }

    public String getValue() { return value; }
    public void setValue(String value) { this.value = value; }
}

