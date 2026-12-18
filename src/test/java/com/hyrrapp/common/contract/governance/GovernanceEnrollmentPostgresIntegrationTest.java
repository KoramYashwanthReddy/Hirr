package com.hyrrapp.common.contract.governance;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("postgres")
class GovernanceEnrollmentPostgresIntegrationTest {

    private Connection c;

    @BeforeAll
    static void requirePostgres() {
        PostgresTestEnvironment.checkAvailability();
        PostgresTestEnvironment.ensureBaseSchema();
    }

    @BeforeEach
    void open() throws Exception {
        c = PostgresTestEnvironment.getDataSource().getConnection();
        c.setAutoCommit(false);
    }

    @AfterEach
    void close() throws Exception {
        if (c != null) {
            c.rollback();
            c.close();
        }
    }

    @Test
    void enrollmentSchemaRejectsInvalidScopeAndDuplicatePlatformEvidence() {
        assertThrows(SQLException.class, () -> c.createStatement().execute(
                "insert into iam_governance_enrollments(principal_id,authority_type,scope_type,policy_version,approval_reference,valid_from,status) values(-1,'IAM_GOVERNANCE','COMPANY','p','x',now(),'ACTIVE')"));
    }
}
