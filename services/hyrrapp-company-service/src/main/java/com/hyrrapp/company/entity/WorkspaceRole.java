package com.hyrrapp.company.entity;

public enum WorkspaceRole {
    WORKSPACE_ADMIN,
    RECRUITER,
    HIRING_MANAGER,
    MEMBER;

    public boolean canManage() {
        return this == WORKSPACE_ADMIN;
    }
}
