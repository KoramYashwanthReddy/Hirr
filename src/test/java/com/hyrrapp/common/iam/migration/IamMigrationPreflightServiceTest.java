package com.hyrrapp.common.iam.migration;

import com.hyrrapp.common.contract.permission.PermissionIdentifierNormalizer;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.permission.compatibility.PermissionCompatibilityService;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.junit.jupiter.api.Assertions.*;

class IamMigrationPreflightServiceTest {
    private final JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
            "jdbc:h2:mem:iam_preflight;MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "sa", ""));
    private final IamMigrationPreflightService service = new IamMigrationPreflightService(jdbc,
            new PermissionCompatibilityService(new PermissionRegistryService(new PermissionIdentifierNormalizer())));

    @Test
    void readsLiveSourceCountsWithoutGrantingAccessOrInventingMappings() {
        jdbc.execute("CREATE TABLE users (role VARCHAR(50), active BOOLEAN, deleted BOOLEAN)");
        jdbc.execute("CREATE TABLE company_members (role VARCHAR(50), status VARCHAR(20))");
        jdbc.execute("CREATE TABLE iam_canonical_roles (canonical_id VARCHAR(160), lifecycle VARCHAR(20))");
        jdbc.execute("CREATE TABLE iam_m54_company_custom_roles (role_code VARCHAR(80), status VARCHAR(24))");
        jdbc.execute("CREATE TABLE iam_legacy_role_mappings (verification_state VARCHAR(20), lifecycle VARCHAR(20))");
        jdbc.execute("CREATE TABLE iam_role_assignments (id BIGINT)");
        jdbc.execute("CREATE TABLE iam_direct_permission_grants (id BIGINT)");
        jdbc.update("INSERT INTO users VALUES ('USER', TRUE, FALSE), ('UNKNOWN_LEGACY', TRUE, FALSE)");
        jdbc.update("INSERT INTO company_members VALUES ('RECRUITER', 'ACTIVE')");
        jdbc.update("INSERT INTO iam_canonical_roles VALUES ('CORE_SYSTEM:USER', 'DRAFT')");
        jdbc.update("INSERT INTO iam_m54_company_custom_roles VALUES ('SPECIALIST_REVIEWER', 'DRAFT')");
        jdbc.update("INSERT INTO iam_legacy_role_mappings VALUES ('UNVERIFIED', 'PROPOSED')");
        jdbc.update("INSERT INTO iam_role_assignments VALUES (1)");

        var inventory = service.inventory();

        assertEquals("NO_GO", inventory.migrationDecision());
        assertEquals(2, inventory.userRoles().stream().mapToLong(IamMigrationPreflightService.Count::records).sum());
        assertEquals(1, inventory.companyMembershipRoles().getFirst().records());
        assertEquals(1, inventory.canonicalAssignments());
        assertEquals(0, inventory.directPermissionGrants());
        assertTrue(inventory.platformDefinitions().contains("USER"));
        assertTrue(inventory.companyDefinitions().contains("RECRUITER"));
        assertEquals("CORE_SYSTEM:USER", inventory.canonicalRoles().getFirst().code());
        assertEquals("SPECIALIST_REVIEWER", inventory.customCompanyRoles().getFirst().code());
        assertTrue(inventory.blockers().stream().anyMatch(value -> value.contains("UNKNOWN_LEGACY")));
        assertTrue(inventory.legacyMappings().stream().anyMatch(value -> value.code().equals("UNVERIFIED")));
    }
}
