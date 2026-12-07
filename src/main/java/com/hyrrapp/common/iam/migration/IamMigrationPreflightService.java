package com.hyrrapp.common.iam.migration;

import com.hyrrapp.common.contract.permission.compatibility.PermissionCompatibilityService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.company.entity.CompanyRole;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class IamMigrationPreflightService {
    private final JdbcTemplate jdbc;
    private final PermissionCompatibilityService permissions;

    public record Count(String code, String status, long records) { }

    public record Inventory(
            int platformRoleDefinitions,
            int companyRoleDefinitions,
            int permissionCatalogEntries,
            List<String> platformDefinitions,
            List<String> companyDefinitions,
            List<Count> userRoles,
            List<Count> companyMembershipRoles,
            List<Count> canonicalRoles,
            List<Count> customCompanyRoles,
            List<Count> legacyMappings,
            long canonicalAssignments,
            long directPermissionGrants,
            String migrationDecision,
            List<String> blockers) { }

    @Transactional(readOnly = true)
    public Inventory inventory() {
        List<Count> userRoles = counts("""
                SELECT role AS code,
                       CASE WHEN active AND NOT deleted THEN 'ACTIVE' ELSE 'INACTIVE' END AS status,
                       COUNT(*) AS record_count
                FROM users
                GROUP BY role, CASE WHEN active AND NOT deleted THEN 'ACTIVE' ELSE 'INACTIVE' END
                ORDER BY role, status
                """);
        List<Count> memberships = counts("""
                SELECT role AS code, status, COUNT(*) AS record_count
                FROM company_members GROUP BY role, status ORDER BY role, status
                """);
        List<Count> canonicalRoles = counts("""
                SELECT canonical_id AS code, lifecycle AS status, COUNT(*) AS record_count
                FROM iam_canonical_roles GROUP BY canonical_id, lifecycle ORDER BY canonical_id, lifecycle
                """);
        List<Count> customCompanyRoles = counts("""
                SELECT role_code AS code, status, COUNT(*) AS record_count
                FROM iam_m54_company_custom_roles
                GROUP BY role_code, status ORDER BY role_code, status
                """);
        List<Count> mappings = counts("""
                SELECT verification_state AS code, lifecycle AS status, COUNT(*) AS record_count
                FROM iam_legacy_role_mappings
                GROUP BY verification_state, lifecycle ORDER BY verification_state, lifecycle
                """);

        Set<String> platformCodes = Arrays.stream(Role.values()).map(Enum::name).collect(Collectors.toSet());
        Set<String> companyCodes = Arrays.stream(CompanyRole.values()).map(Enum::name).collect(Collectors.toSet());
        List<String> blockers = new ArrayList<>();
        for (Count count : userRoles) {
            if (!platformCodes.contains(count.code())) blockers.add("Unrecognized users.role value: " + count.code());
        }
        for (Count count : memberships) {
            if (!companyCodes.contains(count.code())) blockers.add("Unrecognized company_members.role value: " + count.code());
        }
        blockers.add("Semantic role and permission mappings require review and approval before execution");
        blockers.add("Identity, tenant, assignment and historical-reference reconciliation is not verified");

        return new Inventory(Role.values().length, CompanyRole.values().length, permissions.entries().size(),
                platformCodes.stream().sorted().toList(), companyCodes.stream().sorted().toList(),
                userRoles, memberships, canonicalRoles, customCompanyRoles, mappings,
                count("SELECT COUNT(*) FROM iam_role_assignments"),
                count("SELECT COUNT(*) FROM iam_direct_permission_grants"),
                "NO_GO", List.copyOf(blockers));
    }

    private List<Count> counts(String sql) {
        return jdbc.query(sql, (result, row) -> new Count(
                result.getString("code"), result.getString("status"), result.getLong("record_count")));
    }

    private long count(String sql) {
        Long value = jdbc.queryForObject(sql, Long.class);
        if (value == null) throw new IllegalStateException("IAM migration inventory count is unavailable");
        return value;
    }
}
