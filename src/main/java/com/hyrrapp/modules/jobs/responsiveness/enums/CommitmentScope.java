package com.hyrrapp.modules.jobs.responsiveness.enums;

public enum CommitmentScope {
    COMPANY,
    JOB;

    public boolean isJobSpecific() {
        return this == JOB;
    }

    public boolean isCompanyWide() {
        return this == COMPANY;
    }
}

