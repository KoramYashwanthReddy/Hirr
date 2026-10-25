package com.hyrrapp.company.entity;

public enum CompanyRole {
    COMPANY_OWNER,
    COMPANY_ADMIN,
    RECRUITER,
    HIRING_MANAGER,
    INTERVIEWER;

    public boolean isPrivileged() {
        return this == COMPANY_OWNER || this == COMPANY_ADMIN;
    }
}
