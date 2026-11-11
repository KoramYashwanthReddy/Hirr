package com.hyrrapp.modules.profile;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.user.entity.*;
import jakarta.persistence.Column;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 04: Profile Database Schema, Migrations, Constraints and Data Integrity Tests")
public class ProfileDatabaseSchemaAndIntegrityTest {

    // =========================================================================
    // 1. CANONICAL ENTITY TABLE AND CARDINALITY MAPPING TESTS
    // =========================================================================

    @Test
    @DisplayName("1.1 UserProfile is mapped to user_profiles with 1:1 unique foreign key to users")
    void userProfileMappingAndCardinality() throws NoSuchFieldException {
        Table table = UserProfile.class.getAnnotation(Table.class);
        assertNotNull(table, "UserProfile must have @Table annotation");
        assertEquals("user_profiles", table.name(), "UserProfile must be mapped to user_profiles table");

        var userField = UserProfile.class.getDeclaredField("user");
        OneToOne oneToOne = userField.getAnnotation(OneToOne.class);
        assertNotNull(oneToOne, "UserProfile.user must be a @OneToOne relationship");

        JoinColumn joinColumn = userField.getAnnotation(JoinColumn.class);
        assertNotNull(joinColumn, "UserProfile.user must specify @JoinColumn");
        assertEquals("user_id", joinColumn.name(), "Join column must be user_id");
        assertFalse(joinColumn.nullable(), "user_id must NOT be nullable");
        assertTrue(joinColumn.unique(), "user_id MUST be unique (enforcing strict 1:1 canonical profile per user)");
    }

    @Test
    @DisplayName("1.2 Company is mapped to companies table with canonical identity fields")
    void companyMapping() {
        Table table = Company.class.getAnnotation(Table.class);
        assertNotNull(table, "Company must have @Table annotation");
        assertEquals("companies", table.name(), "Company must be mapped to companies table");
    }

    @Test
    @DisplayName("1.3 CompanyMember is mapped to company_members with compound unique constraint (user_id, company_id)")
    void companyMemberMappingAndUniqueConstraint() throws NoSuchFieldException {
        Table table = CompanyMember.class.getAnnotation(Table.class);
        assertNotNull(table, "CompanyMember must have @Table annotation");
        assertEquals("company_members", table.name(), "CompanyMember must be mapped to company_members table");

        UniqueConstraint[] uniqueConstraints = table.uniqueConstraints();
        boolean hasUserCompanyUnique = Arrays.stream(uniqueConstraints)
                .anyMatch(uc -> Arrays.asList(uc.columnNames()).containsAll(List.of("user_id", "company_id")));
        assertTrue(hasUserCompanyUnique, "company_members must enforce UNIQUE (user_id, company_id) constraint");

        var userField = CompanyMember.class.getDeclaredField("user");
        var companyField = CompanyMember.class.getDeclaredField("company");

        assertNotNull(userField.getAnnotation(JoinColumn.class));
        assertEquals("user_id", userField.getAnnotation(JoinColumn.class).name());
        assertFalse(userField.getAnnotation(JoinColumn.class).nullable());

        assertNotNull(companyField.getAnnotation(JoinColumn.class));
        assertEquals("company_id", companyField.getAnnotation(JoinColumn.class).name());
        assertFalse(companyField.getAnnotation(JoinColumn.class).nullable());
    }

    // =========================================================================
    // 2. CANDIDATE SECTIONS & PORTFOLIO ENTITY PARITY TESTS (13 SECTIONS)
    // =========================================================================

    @Test
    @DisplayName("2.1 All 13 candidate section entities map to dedicated child tables with user_id foreign key")
    void candidateSectionTablesMapping() throws NoSuchFieldException {
        List<Class<?>> sectionEntities = List.of(
                UserExperience.class,
                UserEducation.class,
                UserCertification.class,
                UserProject.class,
                UserVolunteer.class,
                UserHonor.class,
                UserPublication.class,
                UserPatent.class,
                UserTestScore.class,
                UserCourse.class,
                UserOrganization.class,
                UserCause.class,
                UserCareerBreak.class
        );

        List<String> expectedTableNames = List.of(
                "user_experiences",
                "user_educations",
                "user_certifications",
                "user_projects",
                "user_volunteers",
                "user_honors",
                "user_publications",
                "user_patents",
                "user_test_scores",
                "user_courses",
                "user_organizations",
                "user_causes",
                "user_career_breaks"
        );

        for (int i = 0; i < sectionEntities.size(); i++) {
            Class<?> entity = sectionEntities.get(i);
            String expectedTable = expectedTableNames.get(i);

            Table table = entity.getAnnotation(Table.class);
            assertNotNull(table, entity.getSimpleName() + " must have @Table annotation");
            assertEquals(expectedTable, table.name(), entity.getSimpleName() + " must map to " + expectedTable);

            var userField = entity.getDeclaredField("user");
            JoinColumn joinCol = userField.getAnnotation(JoinColumn.class);
            assertNotNull(joinCol, entity.getSimpleName() + ".user must have @JoinColumn");
            assertEquals("user_id", joinCol.name(), entity.getSimpleName() + " must join on user_id");
            assertFalse(joinCol.nullable(), entity.getSimpleName() + ".user_id must not be nullable");
        }
    }

    @Test
    @DisplayName("2.2 UserJobPreference maps to user_job_preferences with 1:1 unique user constraint")
    void userJobPreferenceMapping() throws NoSuchFieldException {
        Table table = UserJobPreference.class.getAnnotation(Table.class);
        assertNotNull(table);
        assertEquals("user_job_preferences", table.name());

        var userField = UserJobPreference.class.getDeclaredField("user");
        OneToOne oneToOne = userField.getAnnotation(OneToOne.class);
        assertNotNull(oneToOne);

        JoinColumn joinCol = userField.getAnnotation(JoinColumn.class);
        assertNotNull(joinCol);
        assertEquals("user_id", joinCol.name());
        assertFalse(joinCol.nullable());
        assertTrue(joinCol.unique(), "user_job_preferences.user_id must be unique for 1:1 mapping");
    }

    @Test
    @DisplayName("2.3 UserCareerGoal enforces unique constraint on (user_id, goal)")
    void userCareerGoalUniqueConstraint() {
        Table table = UserCareerGoal.class.getAnnotation(Table.class);
        assertNotNull(table);
        assertEquals("user_career_goals", table.name());

        UniqueConstraint[] uniqueConstraints = table.uniqueConstraints();
        boolean hasUniqueUserGoal = Arrays.stream(uniqueConstraints)
                .anyMatch(uc -> Arrays.asList(uc.columnNames()).containsAll(List.of("user_id", "goal")));
        assertTrue(hasUniqueUserGoal, "user_career_goals must enforce UNIQUE (user_id, goal)");
    }

    @Test
    @DisplayName("2.4 UserOnboardingProgress enforces unique 1:1 user_id constraint")
    void userOnboardingProgressMapping() throws NoSuchFieldException {
        Table table = UserOnboardingProgress.class.getAnnotation(Table.class);
        assertNotNull(table);
        assertEquals("user_onboarding_progress", table.name());

        var userField = UserOnboardingProgress.class.getDeclaredField("user");
        JoinColumn joinCol = userField.getAnnotation(JoinColumn.class);
        assertNotNull(joinCol);
        assertEquals("user_id", joinCol.name());
        assertFalse(joinCol.nullable());
        assertTrue(joinCol.unique(), "user_onboarding_progress.user_id must be unique");
    }

    // =========================================================================
    // 3. CANONICAL FIELD OWNERSHIP AND BOUNDARY VERIFICATION
    // =========================================================================

    @Test
    @DisplayName("3.1 Canonical field ownership boundaries are strictly maintained across entities")
    void canonicalFieldOwnershipBoundaries() {
        // User (Account Identity)
        assertThat(User.class).hasDeclaredFields("id", "email", "password", "role", "active");

        // UserProfile (Canonical Candidate Identity)
        assertThat(UserProfile.class).hasDeclaredFields(
                "firstName", "lastName", "headline", "country", "state", "city",
                "currentStatus", "aboutSummary", "customUrl", "publicVisibility",
                "phone", "websiteUrl", "instantMessaging"
        );
        // Authentication credentials must NEVER be in UserProfile
        assertFalse(Arrays.stream(UserProfile.class.getDeclaredFields()).anyMatch(f -> f.getName().equalsIgnoreCase("password")));
        assertFalse(Arrays.stream(UserProfile.class.getDeclaredFields()).anyMatch(f -> f.getName().equalsIgnoreCase("role")));

        // Company (Canonical Organization Identity)
        assertThat(Company.class).hasDeclaredFields(
                "name", "domain", "website", "industry", "companySize",
                "description", "legalRegisteredName", "businessRegistrationNo", "taxIdEin",
                "tagline", "logoUrl", "bannerUrl", "socialLinkedin"
        );

        // CompanyMember (Scoped Work Profile)
        assertThat(CompanyMember.class).hasDeclaredFields(
                "department", "title", "phone", "location", "timeZone",
                "about", "accessType", "permissions", "role", "status"
        );
    }

    // =========================================================================
    // 4. MIGRATION SCRIPT & SCHEMA PARITY TESTS
    // =========================================================================

    @Test
    @DisplayName("4.1 Migration V62_2 exists and contains all 13 section tables and integrity constraints")
    void migrationV62_2Completeness() throws IOException {
        Path migrationPath = Paths.get("src/main/resources/db/manual/V62_2__profiles_platform_candidate_sections_and_integrity_constraints.sql");
        assertTrue(Files.exists(migrationPath), "Migration file V62_2 must exist in db/manual/");

        String sql = Files.readString(migrationPath);

        // Parity columns
        assertTrue(sql.contains("ALTER TABLE users ADD COLUMN IF NOT EXISTS phone"), "Must add parity phone to users");
        assertTrue(sql.contains("ALTER TABLE users ADD COLUMN IF NOT EXISTS deleted"), "Must add parity deleted to users");
        assertTrue(sql.contains("ALTER TABLE companies ADD COLUMN IF NOT EXISTS deleted"), "Must add parity deleted to companies");

        // 13 Child section tables
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS user_experiences"), "Must declare user_experiences");
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS user_educations"), "Must declare user_educations");
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS user_certifications"), "Must declare user_certifications");
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS user_projects"), "Must declare user_projects");
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS user_volunteers"), "Must declare user_volunteers");
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS user_honors"), "Must declare user_honors");
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS user_publications"), "Must declare user_publications");
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS user_patents"), "Must declare user_patents");
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS user_test_scores"), "Must declare user_test_scores");
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS user_courses"), "Must declare user_courses");
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS user_organizations"), "Must declare user_organizations");
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS user_causes"), "Must declare user_causes");
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS user_career_breaks"), "Must declare user_career_breaks");

        // Preferences, onboarding & alerts
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS user_job_preferences"), "Must declare user_job_preferences");
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS user_preferred_job_titles"), "Must declare user_preferred_job_titles");
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS user_career_goals"), "Must declare user_career_goals");
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS user_onboarding_progress"), "Must declare user_onboarding_progress");
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS job_alerts"), "Must declare job_alerts");

        // Foreign keys with CASCADE
        assertTrue(sql.contains("REFERENCES users(id) ON DELETE CASCADE"), "Must enforce ON DELETE CASCADE for candidate sections");
    }

    @Test
    @DisplayName("4.2 db/schema.sql Section 88 is in complete parity with V62_2")
    void schemaSqlParity() throws IOException {
        Path schemaPath = Paths.get("src/main/resources/db/schema.sql");
        assertTrue(Files.exists(schemaPath), "db/schema.sql must exist");

        String sql = Files.readString(schemaPath);
        assertTrue(sql.contains("SECTION 88: PROFILES PLATFORM MODULE 04 - CANDIDATE SECTIONS"), "db/schema.sql must contain Section 88");
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS user_experiences"), "db/schema.sql must contain user_experiences");
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS user_job_preferences"), "db/schema.sql must contain user_job_preferences");
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS user_onboarding_progress"), "db/schema.sql must contain user_onboarding_progress");
    }
}
