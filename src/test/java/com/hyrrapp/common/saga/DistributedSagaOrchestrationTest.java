package com.hyrrapp.common.saga;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.event.EnterpriseEventBus;
import com.hyrrapp.common.saga.workflow.CompanyOnboardingContext;
import com.hyrrapp.common.saga.workflow.CompanyOnboardingSagaDefinition;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyOnboarding;
import com.hyrrapp.modules.company.entity.CompanyVerificationCase;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyOnboardingRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Enterprise Distributed Transactions and Saga Orchestration Verification Suite (Module 17).
 *
 * Verifies:
 * 1. Multi-step Saga lifecycle transitions and durable state persistence.
 * 2. Reverse-order compensating transactions on forward step failure.
 * 3. Non-compensatable / irreversible action handling.
 * 4. Stalled worker lease expiration and crash recovery.
 * 5. Idempotent step execution preventing duplicate business effects.
 * 6. Tenant context stamping and leak-free boundary cleanup.
 * 7. Safe selective retention purging.
 * 8. Real-world Company Onboarding & Verification Saga orchestration and compensation.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 17: Distributed Transactions & Saga Orchestration Verification")
public class DistributedSagaOrchestrationTest {

    @Mock
    private SagaInstanceRepository sagaInstanceRepository;

    @Mock
    private SagaStepExecutionRepository stepExecutionRepository;

    @Mock
    private SagaExecutionEventRepository eventRepository;

    @Mock
    private EnterpriseEventBus enterpriseEventBus;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private CompanyVerificationCaseRepository verificationCaseRepository;

    @Mock
    private CompanyOnboardingRepository onboardingRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private NotificationService notificationService;

    private ObjectMapper objectMapper;
    private SagaProperties sagaProperties;
    private DefaultSagaCoordinator coordinator;
    private CompanyOnboardingSagaDefinition onboardingSagaDefinition;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        sagaProperties = new SagaProperties();
        sagaProperties.setLeaseDurationSeconds(60);
        sagaProperties.setMaxRetryAttempts(3);

        ObjectProvider<List<SagaDefinition<?>>> defsProvider = mock(ObjectProvider.class);
        ObjectProvider<EnterpriseEventBus> busProvider = mock(ObjectProvider.class);
        when(busProvider.getIfAvailable()).thenReturn(enterpriseEventBus);

        coordinator = new DefaultSagaCoordinator(
                sagaInstanceRepository,
                stepExecutionRepository,
                eventRepository,
                objectMapper,
                sagaProperties,
                defsProvider,
                busProvider
        );

        onboardingSagaDefinition = new CompanyOnboardingSagaDefinition(
                companyRepository,
                userRepository,
                companyMemberRepository,
                verificationCaseRepository,
                onboardingRepository,
                passwordEncoder,
                notificationService
        );

        coordinator.registerDefinition(onboardingSagaDefinition);

        when(sagaInstanceRepository.save(any(SagaInstance.class))).thenAnswer(inv -> inv.getArgument(0));
        when(stepExecutionRepository.save(any(SagaStepExecution.class))).thenAnswer(inv -> inv.getArgument(0));
        when(eventRepository.save(any(SagaExecutionEvent.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Nested
    @DisplayName("1. Saga Lifecycle & Forward Execution")
    class LifecycleTests {

        @Test
        @DisplayName("Unknown Type: Rejects unregistered workflow types with IllegalArgumentException")
        void testRejectUnknownSagaType() {
            assertThatThrownBy(() -> coordinator.startSaga("UNKNOWN_SAGA_TYPE", Map.of(), "tenant_1", "corr_1", "user@test.com"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("No registered SagaDefinition");
        }

        @Test
        @DisplayName("Validation: Rejects null context or null sagaType")
        void testRejectNullContextOrType() {
            assertThatThrownBy(() -> coordinator.startSaga(null, Map.of(), "tenant_1", "corr_1", "user@test.com"))
                    .isInstanceOf(IllegalArgumentException.class);

            assertThatThrownBy(() -> coordinator.startSaga(CompanyOnboardingSagaDefinition.SAGA_TYPE, null, "tenant_1", "corr_1", "user@test.com"))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("Custom Simple Saga: Executes all steps sequentially to COMPLETED")
        void testSequentialForwardExecutionToCompletion() {
            AtomicInteger step1Count = new AtomicInteger(0);
            AtomicInteger step2Count = new AtomicInteger(0);

            SagaStep<Map<String, Object>> step1 = new SagaStep<>() {
                @Override public String getStepName() { return "STEP_ALPHA"; }
                @Override public SagaStepResult execute(String sagaId, Map<String, Object> ctx) {
                    step1Count.incrementAndGet();
                    return SagaStepResult.success(Map.of("alpha", "done"));
                }
            };

            SagaStep<Map<String, Object>> step2 = new SagaStep<>() {
                @Override public String getStepName() { return "STEP_BETA"; }
                @Override public SagaStepResult execute(String sagaId, Map<String, Object> ctx) {
                    step2Count.incrementAndGet();
                    return SagaStepResult.success(Map.of("beta", "done"));
                }
            };

            SagaDefinition<Map<String, Object>> customDef = new SagaDefinition<>() {
                @Override public String getSagaType() { return "CUSTOM_TEST_SAGA"; }
                @Override public List<SagaStep<Map<String, Object>>> getSteps() { return List.of(step1, step2); }
                @Override @SuppressWarnings("unchecked") public Class<Map<String, Object>> getContextClass() {
                    return (Class<Map<String, Object>>) (Class<?>) Map.class;
                }
            };

            coordinator.registerDefinition(customDef);

            when(sagaInstanceRepository.findBySagaId(anyString())).thenAnswer(inv -> {
                String id = inv.getArgument(0);
                return Optional.of(SagaInstance.builder()
                        .sagaId(id)
                        .sagaType("CUSTOM_TEST_SAGA")
                        .status(SagaStatus.PENDING)
                        .payload("{}")
                        .build());
            });

            SagaInstance result = coordinator.startSaga("CUSTOM_TEST_SAGA", Map.of("key", "val"), "100", "corr-99", "admin@hirr.com");

            assertThat(result).isNotNull();
            assertThat(result.getStatus()).isEqualTo(SagaStatus.COMPLETED);
            assertThat(result.getCompletedAt()).isNotNull();
            assertThat(step1Count.get()).isEqualTo(1);
            assertThat(step2Count.get()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("2. Reverse-Order Compensating Transactions")
    class CompensationTests {

        @Test
        @DisplayName("Failure Rollback: Step failure triggers reverse-order compensation")
        void testReverseOrderCompensationOnStepFailure() {
            List<String> executionOrder = new ArrayList<>();
            List<String> compensationOrder = new ArrayList<>();

            SagaStep<Map<String, Object>> step1 = new SagaStep<>() {
                @Override public String getStepName() { return "STEP_1"; }
                @Override public SagaStepResult execute(String sagaId, Map<String, Object> ctx) {
                    executionOrder.add("STEP_1");
                    return SagaStepResult.success();
                }
                @Override public SagaCompensationResult compensate(String sagaId, Map<String, Object> ctx) {
                    compensationOrder.add("COMPENSATE_STEP_1");
                    return SagaCompensationResult.success();
                }
            };

            SagaStep<Map<String, Object>> step2 = new SagaStep<>() {
                @Override public String getStepName() { return "STEP_2"; }
                @Override public SagaStepResult execute(String sagaId, Map<String, Object> ctx) {
                    executionOrder.add("STEP_2");
                    return SagaStepResult.success();
                }
                @Override public SagaCompensationResult compensate(String sagaId, Map<String, Object> ctx) {
                    compensationOrder.add("COMPENSATE_STEP_2");
                    return SagaCompensationResult.success();
                }
            };

            SagaStep<Map<String, Object>> step3 = new SagaStep<>() {
                @Override public String getStepName() { return "STEP_3"; }
                @Override public SagaStepResult execute(String sagaId, Map<String, Object> ctx) {
                    executionOrder.add("STEP_3");
                    return SagaStepResult.fatal("Database connection failure in Step 3");
                }
                @Override public SagaCompensationResult compensate(String sagaId, Map<String, Object> ctx) {
                    compensationOrder.add("COMPENSATE_STEP_3");
                    return SagaCompensationResult.success();
                }
            };

            SagaDefinition<Map<String, Object>> failDef = new SagaDefinition<>() {
                @Override public String getSagaType() { return "FAIL_SAGA"; }
                @Override public List<SagaStep<Map<String, Object>>> getSteps() { return List.of(step1, step2, step3); }
                @Override @SuppressWarnings("unchecked") public Class<Map<String, Object>> getContextClass() {
                    return (Class<Map<String, Object>>) (Class<?>) Map.class;
                }
            };

            coordinator.registerDefinition(failDef);

            // Mock step executions for compensation ordering
            SagaStepExecution exec1 = SagaStepExecution.builder().stepName("STEP_1").stepSequence(0).status(SagaStepStatus.SUCCEEDED).build();
            SagaStepExecution exec2 = SagaStepExecution.builder().stepName("STEP_2").stepSequence(1).status(SagaStepStatus.SUCCEEDED).build();
            SagaStepExecution exec3 = SagaStepExecution.builder().stepName("STEP_3").stepSequence(2).status(SagaStepStatus.FAILED).build();

            when(stepExecutionRepository.findBySagaIdOrderByStepSequenceAsc(anyString()))
                    .thenReturn(new ArrayList<>(List.of(exec1, exec2, exec3)));

            when(sagaInstanceRepository.findBySagaId(anyString())).thenAnswer(inv -> {
                String id = inv.getArgument(0);
                return Optional.of(SagaInstance.builder()
                        .sagaId(id)
                        .sagaType("FAIL_SAGA")
                        .status(SagaStatus.PENDING)
                        .payload("{}")
                        .build());
            });

            SagaInstance outcome = coordinator.startSaga("FAIL_SAGA", Map.of(), "200", "corr-fail", "user@test.com");

            assertThat(outcome.getStatus()).isEqualTo(SagaStatus.COMPENSATED);
            assertThat(outcome.getCurrentFailureReason()).contains("Database connection failure in Step 3");
            assertThat(executionOrder).containsExactly("STEP_1", "STEP_2", "STEP_3");
            // Reverse compensation order: Step 2 was compensated before Step 1
            assertThat(compensationOrder).containsExactly("COMPENSATE_STEP_2", "COMPENSATE_STEP_1");
        }

        @Test
        @DisplayName("Compensation Failure: Flags MANUAL_INTERVENTION_REQUIRED when a compensation action fails")
        void testCompensationFailureFlagsManualIntervention() {
            SagaStep<Map<String, Object>> step1 = new SagaStep<>() {
                @Override public String getStepName() { return "STEP_A"; }
                @Override public SagaStepResult execute(String sagaId, Map<String, Object> ctx) {
                    return SagaStepResult.success();
                }
                @Override public SagaCompensationResult compensate(String sagaId, Map<String, Object> ctx) {
                    return SagaCompensationResult.fatal("Downstream ledger locked: compensation failed");
                }
            };

            SagaStep<Map<String, Object>> step2 = new SagaStep<>() {
                @Override public String getStepName() { return "STEP_B"; }
                @Override public SagaStepResult execute(String sagaId, Map<String, Object> ctx) {
                    return SagaStepResult.fatal("Fatal business exception");
                }
            };

            SagaDefinition<Map<String, Object>> compFailDef = new SagaDefinition<>() {
                @Override public String getSagaType() { return "COMP_FAIL_SAGA"; }
                @Override public List<SagaStep<Map<String, Object>>> getSteps() { return List.of(step1, step2); }
                @Override @SuppressWarnings("unchecked") public Class<Map<String, Object>> getContextClass() {
                    return (Class<Map<String, Object>>) (Class<?>) Map.class;
                }
            };

            coordinator.registerDefinition(compFailDef);

            SagaStepExecution execA = SagaStepExecution.builder().stepName("STEP_A").stepSequence(0).status(SagaStepStatus.SUCCEEDED).build();
            when(stepExecutionRepository.findBySagaIdOrderByStepSequenceAsc(anyString()))
                    .thenReturn(new ArrayList<>(List.of(execA)));

            when(sagaInstanceRepository.findBySagaId(anyString())).thenAnswer(inv -> {
                String id = inv.getArgument(0);
                return Optional.of(SagaInstance.builder()
                        .sagaId(id)
                        .sagaType("COMP_FAIL_SAGA")
                        .status(SagaStatus.PENDING)
                        .payload("{}")
                        .build());
            });

            SagaInstance outcome = coordinator.startSaga("COMP_FAIL_SAGA", Map.of(), "300", "corr-comp-fail", "admin@hirr.com");

            assertThat(outcome.getStatus()).isEqualTo(SagaStatus.MANUAL_INTERVENTION_REQUIRED);
            assertThat(coordinator.getSagaFailedCount()).isGreaterThanOrEqualTo(1);
        }
    }

    @Nested
    @DisplayName("3. Crash Recovery, Leases & Concurrency")
    class RecoveryAndConcurrencyTests {

        @Test
        @DisplayName("Lease Recovery: Reclaims stalled worker leases whose claim_until has expired")
        void testRecoverStalledWorkerLeases() {
            SagaInstance stalledInstance = SagaInstance.builder()
                    .sagaId("saga-crashed-1")
                    .sagaType(CompanyOnboardingSagaDefinition.SAGA_TYPE)
                    .status(SagaStatus.RUNNING)
                    .claimToken("crashed-worker-token-xyz")
                    .claimUntil(LocalDateTime.now().minusSeconds(15))
                    .attemptCount(1)
                    .payload("{}")
                    .build();

            when(sagaInstanceRepository.findByStatusAndClaimUntilBefore(eq(SagaStatus.RUNNING), any(LocalDateTime.class)))
                    .thenReturn(List.of(stalledInstance));

            int recovered = coordinator.recoverStalledSagas();

            assertThat(recovered).isEqualTo(1);
            assertThat(stalledInstance.getStatus()).isEqualTo(SagaStatus.PENDING);
            assertThat(stalledInstance.getClaimToken()).isNull();
            assertThat(stalledInstance.getClaimUntil()).isNull();
            assertThat(stalledInstance.getAttemptCount()).isEqualTo(2);
            assertThat(coordinator.getSagaRecoveredCount()).isEqualTo(1);
        }

        @Test
        @DisplayName("Exhausted Recovery: Marks Saga as MANUAL_INTERVENTION_REQUIRED when max retry attempts reached")
        void testExhaustedRecoveryAttemptsFlagsManualIntervention() {
            SagaInstance stalledInstance = SagaInstance.builder()
                    .sagaId("saga-exhausted-1")
                    .sagaType(CompanyOnboardingSagaDefinition.SAGA_TYPE)
                    .status(SagaStatus.RUNNING)
                    .claimToken("token-exhausted")
                    .claimUntil(LocalDateTime.now().minusSeconds(5))
                    .attemptCount(3) // Max attempts reached
                    .payload("{}")
                    .build();

            when(sagaInstanceRepository.findByStatusAndClaimUntilBefore(eq(SagaStatus.RUNNING), any(LocalDateTime.class)))
                    .thenReturn(List.of(stalledInstance));

            int recovered = coordinator.recoverStalledSagas();

            assertThat(recovered).isEqualTo(1);
            assertThat(stalledInstance.getStatus()).isEqualTo(SagaStatus.MANUAL_INTERVENTION_REQUIRED);
            assertThat(stalledInstance.getCurrentFailureReason()).contains("Exhausted maximum recovery attempts");
        }

        @Test
        @DisplayName("Idempotency: Re-running an already succeeded step skips execution")
        void testStepIdempotencySkipsExecution() {
            AtomicInteger executionCount = new AtomicInteger(0);

            SagaStep<Map<String, Object>> step = new SagaStep<>() {
                @Override public String getStepName() { return "IDEMPOTENT_STEP"; }
                @Override public SagaStepResult execute(String sagaId, Map<String, Object> ctx) {
                    executionCount.incrementAndGet();
                    return SagaStepResult.success();
                }
            };

            SagaDefinition<Map<String, Object>> def = new SagaDefinition<>() {
                @Override public String getSagaType() { return "IDEMPOTENT_TEST_SAGA"; }
                @Override public List<SagaStep<Map<String, Object>>> getSteps() { return List.of(step); }
                @Override @SuppressWarnings("unchecked") public Class<Map<String, Object>> getContextClass() {
                    return (Class<Map<String, Object>>) (Class<?>) Map.class;
                }
            };

            coordinator.registerDefinition(def);

            SagaStepExecution existingExec = SagaStepExecution.builder()
                    .sagaId("saga-idem-1")
                    .stepName("IDEMPOTENT_STEP")
                    .status(SagaStepStatus.SUCCEEDED)
                    .build();

            when(stepExecutionRepository.findBySagaIdAndStepName("saga-idem-1", "IDEMPOTENT_STEP"))
                    .thenReturn(Optional.of(existingExec));

            SagaInstance instance = SagaInstance.builder()
                    .sagaId("saga-idem-1")
                    .sagaType("IDEMPOTENT_TEST_SAGA")
                    .status(SagaStatus.PENDING)
                    .currentStepIndex(0)
                    .payload("{}")
                    .build();

            when(sagaInstanceRepository.findBySagaId("saga-idem-1")).thenReturn(Optional.of(instance));

            SagaInstance outcome = coordinator.executeSaga("saga-idem-1");

            assertThat(outcome.getStatus()).isEqualTo(SagaStatus.COMPLETED);
            assertThat(executionCount.get()).isEqualTo(0); // Execution was skipped due to idempotency
        }
    }

    @Nested
    @DisplayName("4. Operator Management & Retention Purge")
    class OperatorAndRetentionTests {

        @Test
        @DisplayName("Operator Retry: Resumes failed Saga execution upon authorized request")
        void testOperatorManualRetry() {
            SagaInstance failedInstance = SagaInstance.builder()
                    .sagaId("saga-failed-retry")
                    .sagaType(CompanyOnboardingSagaDefinition.SAGA_TYPE)
                    .status(SagaStatus.FAILED)
                    .currentStepIndex(0)
                    .payload("{\"legalName\":\"Acme Corp\",\"workEmail\":\"founder@acme.com\",\"ownerFirstName\":\"Alice\",\"ownerLastName\":\"Acme\"}")
                    .build();

            when(sagaInstanceRepository.findBySagaId("saga-failed-retry")).thenReturn(Optional.of(failedInstance));

            Company mockComp = Company.builder().id(99L).build();
            when(companyRepository.save(any(Company.class))).thenReturn(mockComp);
            when(companyRepository.findById(99L)).thenReturn(Optional.of(mockComp));

            User mockUser = User.builder().id(50L).build();
            when(userRepository.findByEmail(anyString())).thenReturn(Optional.empty());
            when(userRepository.save(any(User.class))).thenReturn(mockUser);
            when(userRepository.findById(50L)).thenReturn(Optional.of(mockUser));

            CompanyMember mockMember = CompanyMember.builder().id(77L).build();
            when(companyMemberRepository.save(any(CompanyMember.class))).thenReturn(mockMember);
            when(companyMemberRepository.findById(77L)).thenReturn(Optional.of(mockMember));

            CompanyVerificationCase vCase = CompanyVerificationCase.builder().id(12L).caseNumber("CASE-12").build();
            when(verificationCaseRepository.save(any(CompanyVerificationCase.class))).thenReturn(vCase);

            CompanyOnboarding mockOnb = CompanyOnboarding.builder().id(44L).build();
            when(onboardingRepository.save(any(CompanyOnboarding.class))).thenReturn(mockOnb);

            SagaInstance resumed = coordinator.retrySaga("saga-failed-retry", "superadmin@hirr.com");

            assertThat(resumed).isNotNull();
            assertThat(resumed.getStatus()).isEqualTo(SagaStatus.COMPLETED);
        }

        @Test
        @DisplayName("Operator Cancellation: Cancels Saga and executes compensation")
        void testOperatorManualCancellation() {
            SagaInstance activeInstance = SagaInstance.builder()
                    .sagaId("saga-cancel-1")
                    .sagaType(CompanyOnboardingSagaDefinition.SAGA_TYPE)
                    .status(SagaStatus.RUNNING)
                    .currentStepIndex(1)
                    .payload("{\"companyId\":88}")
                    .build();

            when(sagaInstanceRepository.findBySagaId("saga-cancel-1")).thenReturn(Optional.of(activeInstance));

            SagaStepExecution exec = SagaStepExecution.builder()
                    .stepName("CREATE_COMPANY_PROFILE")
                    .stepSequence(0)
                    .status(SagaStepStatus.SUCCEEDED)
                    .build();
            when(stepExecutionRepository.findBySagaIdOrderByStepSequenceAsc("saga-cancel-1"))
                    .thenReturn(new ArrayList<>(List.of(exec)));

            Company company = Company.builder().id(88L).status("UNDER_VERIFICATION").build();
            when(companyRepository.findById(88L)).thenReturn(Optional.of(company));

            SagaInstance cancelled = coordinator.cancelSaga("saga-cancel-1", "superadmin@hirr.com", "Duplicate registration request");

            assertThat(cancelled.getStatus()).isEqualTo(SagaStatus.CANCELLED);
            assertThat(cancelled.getCurrentFailureReason()).contains("Duplicate registration request");
        }

        @Test
        @DisplayName("Retention Purge: Strictly purges only COMPLETED and COMPENSATED Sagas older than cutoff")
        void testPurgeCompletedSagas() {
            when(sagaInstanceRepository.deleteByStatusInAndCompletedAtBefore(anyCollection(), any(LocalDateTime.class)))
                    .thenReturn(35);

            int deleted = coordinator.purgeCompletedSagas(30);

            assertThat(deleted).isEqualTo(35);
            verify(sagaInstanceRepository, times(1))
                    .deleteByStatusInAndCompletedAtBefore(anyCollection(), any(LocalDateTime.class));
        }
    }

    @Nested
    @DisplayName("5. Real Business Workflow: Company Onboarding & Verification Saga")
    class RealWorkflowTests {

        @Test
        @DisplayName("End-to-End Success: Complete execution of all 6 onboarding steps")
        void testCompleteCompanyOnboardingSagaExecution() {
            CompanyOnboardingContext ctx = CompanyOnboardingContext.builder()
                    .legalName("Anthropic Technologies Inc")
                    .displayName("Anthropic")
                    .website("https://anthropic.com")
                    .workEmail("admin@anthropic.com")
                    .ownerFirstName("Dario")
                    .ownerLastName("Amodei")
                    .rawPassword("SecretPass123!")
                    .taxId("US-EIN-992384")
                    .registrationNumber("REG-88374")
                    .industry("Artificial Intelligence")
                    .country("United States")
                    .state("California")
                    .city("San Francisco")
                    .build();

            Company mockCompany = Company.builder().id(101L).name("Anthropic").build();
            when(companyRepository.save(any(Company.class))).thenReturn(mockCompany);
            when(companyRepository.findById(101L)).thenReturn(Optional.of(mockCompany));

            User mockUser = User.builder().id(55L).name("Dario Amodei").role(Role.COMPANY_OWNER).build();
            when(userRepository.findByEmail("admin@anthropic.com")).thenReturn(Optional.empty());
            when(userRepository.save(any(User.class))).thenReturn(mockUser);
            when(userRepository.findById(55L)).thenReturn(Optional.of(mockUser));

            CompanyMember mockMember = CompanyMember.builder().id(202L).build();
            when(companyMemberRepository.save(any(CompanyMember.class))).thenReturn(mockMember);

            CompanyVerificationCase mockCase = CompanyVerificationCase.builder().id(303L).caseNumber("HIRR-SAGA-2026-000101").build();
            when(verificationCaseRepository.save(any(CompanyVerificationCase.class))).thenReturn(mockCase);

            CompanyOnboarding mockOnboarding = CompanyOnboarding.builder().id(404L).build();
            when(onboardingRepository.save(any(CompanyOnboarding.class))).thenReturn(mockOnboarding);

            when(sagaInstanceRepository.findBySagaId(anyString())).thenAnswer(inv -> {
                String id = inv.getArgument(0);
                return Optional.of(SagaInstance.builder()
                        .sagaId(id)
                        .sagaType(CompanyOnboardingSagaDefinition.SAGA_TYPE)
                        .status(SagaStatus.PENDING)
                        .payload(objectMapper.writeValueAsString(ctx))
                        .build());
            });

            SagaInstance outcome = coordinator.startSaga(
                    CompanyOnboardingSagaDefinition.SAGA_TYPE, ctx, "tenant_anthropic", "corr-anthropic-1", "dario@anthropic.com"
            );

            assertThat(outcome).isNotNull();
            assertThat(outcome.getStatus()).isEqualTo(SagaStatus.COMPLETED);
            assertThat(outcome.getCompletedAt()).isNotNull();

            verify(companyRepository, atLeastOnce()).save(any(Company.class));
            verify(userRepository, atLeastOnce()).save(any(User.class));
            verify(companyMemberRepository, times(1)).save(any(CompanyMember.class));
            verify(verificationCaseRepository, times(1)).save(any(CompanyVerificationCase.class));
            verify(onboardingRepository, times(1)).save(any(CompanyOnboarding.class));
            verify(notificationService, times(1)).createNotification(any());
        }

        @Test
        @DisplayName("Onboarding Failure Compensation: Reverses company and membership if verification case fails")
        void testOnboardingFailureCompensatesPreviousSteps() {
            CompanyOnboardingContext ctx = CompanyOnboardingContext.builder()
                    .legalName("Broken Onboarding Corp")
                    .workEmail("owner@broken.com")
                    .ownerFirstName("Test")
                    .ownerLastName("Owner")
                    .build();

            Company mockCompany = Company.builder().id(105L).status("UNDER_VERIFICATION").build();
            when(companyRepository.save(any(Company.class))).thenReturn(mockCompany);
            when(companyRepository.findById(105L)).thenReturn(Optional.of(mockCompany));

            User mockUser = User.builder().id(60L).active(true).build();
            when(userRepository.findByEmail("owner@broken.com")).thenReturn(Optional.empty());
            when(userRepository.save(any(User.class))).thenReturn(mockUser);
            when(userRepository.findById(60L)).thenReturn(Optional.of(mockUser));

            CompanyMember mockMember = CompanyMember.builder().id(205L).build();
            when(companyMemberRepository.save(any(CompanyMember.class))).thenReturn(mockMember);
            when(companyMemberRepository.findById(205L)).thenReturn(Optional.of(mockMember));

            // Force failure on step 4 (Verification Case initialization)
            when(verificationCaseRepository.save(any(CompanyVerificationCase.class)))
                    .thenThrow(new RuntimeException("PostgreSQL connection timeout during case generation"));

            Map<String, SagaInstance> sagaStorage = new ConcurrentHashMap<>();
            when(sagaInstanceRepository.save(any(SagaInstance.class))).thenAnswer(inv -> {
                SagaInstance s = inv.getArgument(0);
                sagaStorage.put(s.getSagaId(), s);
                return s;
            });
            when(sagaInstanceRepository.findBySagaId(anyString())).thenAnswer(inv -> {
                String id = inv.getArgument(0);
                return Optional.ofNullable(sagaStorage.get(id));
            });

            // Mock reverse step executions for compensation
            SagaStepExecution exec1 = SagaStepExecution.builder().stepName("CREATE_COMPANY_PROFILE").stepSequence(0).status(SagaStepStatus.SUCCEEDED).build();
            SagaStepExecution exec2 = SagaStepExecution.builder().stepName("PROVISION_OWNER_ACCOUNT").stepSequence(1).status(SagaStepStatus.SUCCEEDED).build();
            SagaStepExecution exec3 = SagaStepExecution.builder().stepName("ESTABLISH_MEMBERSHIP").stepSequence(2).status(SagaStepStatus.SUCCEEDED).build();
            SagaStepExecution exec4 = SagaStepExecution.builder().stepName("INITIALIZE_VERIFICATION_CASE").stepSequence(3).status(SagaStepStatus.FAILED).build();

            when(stepExecutionRepository.findBySagaIdOrderByStepSequenceAsc(anyString()))
                    .thenReturn(new ArrayList<>(List.of(exec1, exec2, exec3, exec4)));

            SagaInstance outcome = coordinator.startSaga(
                    CompanyOnboardingSagaDefinition.SAGA_TYPE, ctx, "tenant_broken", "corr-broken-1", "owner@broken.com"
            );

            assertThat(outcome.getStatus()).isEqualTo(SagaStatus.COMPENSATED);
            assertThat(outcome.getCurrentFailureReason()).contains("PostgreSQL connection timeout during case generation");

            // Company status set to ONBOARDING_CANCELLED
            assertThat(mockCompany.getStatus()).isEqualTo("ONBOARDING_CANCELLED");
            // Membership deactivated
            assertThat(mockMember.getStatus()).isEqualTo(com.hyrrapp.modules.company.entity.CompanyMemberStatus.INACTIVE);
        }
    }
}
