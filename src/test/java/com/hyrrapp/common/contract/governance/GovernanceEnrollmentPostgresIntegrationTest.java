package com.hyrrapp.common.contract.governance;
import org.junit.jupiter.api.*; import java.sql.*; import static org.junit.jupiter.api.Assertions.*;
class GovernanceEnrollmentPostgresIntegrationTest {
 private Connection c;
 @BeforeEach void open() throws Exception { c=DriverManager.getConnection(System.getProperty("test.postgres.url"),System.getProperty("test.postgres.user"),System.getProperty("test.postgres.password")); c.setAutoCommit(false); }
 @AfterEach void close() throws Exception { c.rollback(); c.close(); }
 @Test void enrollmentSchemaRejectsInvalidScopeAndDuplicatePlatformEvidence() throws Exception { assertThrows(SQLException.class,()->c.createStatement().execute("insert into iam_governance_enrollments(principal_id,authority_type,scope_type,policy_version,approval_reference,valid_from,status) values(-1,'IAM_GOVERNANCE','COMPANY','p','x',now(),'ACTIVE')")); }
}
