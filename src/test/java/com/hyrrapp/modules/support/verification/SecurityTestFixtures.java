package com.hyrrapp.modules.support.verification;

import com.hyrrapp.modules.auth.entity.Role;

/** Deterministic, non-production fixture descriptors for security tests. */
public final class SecurityTestFixtures {
    private SecurityTestFixtures() { }

    public record TenantFixture(String companyId, String workspaceId) { }
    public record PrincipalFixture(String subject, Role role, String companyId, String workspaceId) { }

    public static TenantFixture companyA() { return new TenantFixture("test-company-a", "test-workspace-a"); }
    public static TenantFixture companyB() { return new TenantFixture("test-company-b", "test-workspace-b"); }
    public static PrincipalFixture userA() { return new PrincipalFixture("test-user-a", Role.USER, companyA().companyId(), companyA().workspaceId()); }
    public static PrincipalFixture userB() { return new PrincipalFixture("test-user-b", Role.USER, companyB().companyId(), companyB().workspaceId()); }
    public static PrincipalFixture platformAdmin() { return new PrincipalFixture("test-platform-admin", Role.SYSTEM_ADMIN, null, null); }
}
