package com.hyrrapp.modules.recruitment.compensation.enums;

public enum CompensationPayPeriod {
    HOURLY,
    WEEKLY,
    BI_WEEKLY,
    MONTHLY,
    ANNUAL,
    OTHER;

    public static CompensationPayPeriod fromString(String val) {
        if (val == null || val.isBlank()) return ANNUAL;
        String upper = val.trim().toUpperCase().replace("-", "_").replace(" ", "_");
        try {
            return CompensationPayPeriod.valueOf(upper);
        } catch (IllegalArgumentException e) {
            if (upper.contains("HOUR")) return HOURLY;
            if (upper.contains("MONTH")) return MONTHLY;
            if (upper.contains("YEAR") || upper.contains("ANNU")) return ANNUAL;
            if (upper.contains("WEEK")) return WEEKLY;
            return OTHER;
        }
    }
}

