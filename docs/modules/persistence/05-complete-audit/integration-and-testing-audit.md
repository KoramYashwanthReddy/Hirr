# persistence integration/testing audit

Test candidates:

- frontend/tests\data-ownership-persistence-dashboard.test.mjs
- src/test/java\com\hyrrapp\common\persistence\PostgresTestEnvironment.java
- src/test/java\com\hyrrapp\common\persistence\PostgresTestEnvironmentSafetyTest.java
- src/test/java\com\hyrrapp\modules\calendar\repository\CalendarPersistenceTest.java
- src/test/java\com\hyrrapp\modules\company\VerificationPersistenceRepositoryTest.java
- src/test/java\com\hyrrapp\modules\jobs\Module36SubscriptionConcurrencyAndPersistenceIntegrationTest.java
- src/test/java\com\hyrrapp\modules\persistence\DatabaseMigrationGovernanceTest.java
- src/test/java\com\hyrrapp\modules\persistence\DatabaseOwnershipAndMigrationTest.java
- src/test/java\com\hyrrapp\modules\persistence\DatabaseOwnershipGuardrailTest.java
- src/test/java\com\hyrrapp\modules\persistence\Module16ScalarIdAndDomainReferenceArchitectureTest.java
- src/test/java\com\hyrrapp\modules\persistence\Module17PerServiceDatabaseArchitectureTest.java
- src/test/java\com\hyrrapp\modules\persistence\Module18TransactionalOutboxArchitectureTest.java
- src/test/java\com\hyrrapp\modules\persistence\Module19OutboxRelayArchitectureTest.java
- src/test/java\com\hyrrapp\modules\persistence\Module46DatabaseMigrationSafetyAndIntegrityTest.java
- src/test/java\com\hyrrapp\modules\persistence\Module48ServiceDataIsolationAndMigrationRecoveryTest.java
- src/test/java\com\hyrrapp\modules\persistence\PersistenceIntegrityTest.java
- src/test/java\com\hyrrapp\modules\profile\ProfileEditingAndDataPersistenceTest.java
- src/test/java\com\hyrrapp\modules\recommendation\RecommendationPersistenceEntityTest.java
- src/test/java\com\hyrrapp\modules\recommendation\RecommendationPersistenceServiceTest.java
- src/test/java\com\hyrrapp\modules\resumeintelligence\versioning\ResumeVersionDomainAndPersistenceTest.java
- src/test/java\com\hyrrapp\modules\support\identity\SupportRoleAssignmentPersistenceTest.java
- src/test/java\com\hyrrapp\modules\support\persistence\controller\PersistenceGovernanceControllerTest.java
- src/test/java\com\hyrrapp\modules\support\persistence\service\PersistenceGovernanceServiceTest.java

SQL candidates:

- No matching source evidence found by this inventory scan.

No module-specific tests or provider connections were run.
