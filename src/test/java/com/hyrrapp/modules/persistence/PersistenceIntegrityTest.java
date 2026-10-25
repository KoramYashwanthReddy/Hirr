package com.hyrrapp.modules.persistence;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.service.ApplicationPipelineService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interview.repository.InterviewStatusHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class PersistenceIntegrityTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private ApplicationStatusHistoryRepository applicationStatusHistoryRepository;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private InterviewStatusHistoryRepository interviewStatusHistoryRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ApplicationPipelineService applicationPipelineService;

    @BeforeEach
    void setUp() {
        interviewStatusHistoryRepository.deleteAll();
        interviewRepository.deleteAll();
        applicationStatusHistoryRepository.deleteAll();
        jobApplicationRepository.deleteAll();
        userRepository.deleteAll();
    }

    private User createTestUser(String email) {
        return userRepository.save(User.builder()
                .name("Test User")
                .firstName("Test")
                .lastName("User")
                .email(email)
                .password(passwordEncoder.encode("Password123"))
                .role(Role.USER)
                .active(true)
                .enabled(true)
                .build());
    }

    @Test
    @DisplayName("Unique Constraint: Duplicate email insertion must throw DataIntegrityViolationException")
    void testUniqueEmailConstraint() {
        createTestUser("unique@example.com");

        User duplicateUser = User.builder()
                .name("Duplicate User")
                .firstName("Duplicate")
                .lastName("User")
                .email("unique@example.com")
                .password("Password123")
                .role(Role.USER)
                .active(true)
                .build();

        assertThatThrownBy(() -> userRepository.saveAndFlush(duplicateUser))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Foreign Key Constraint: Interview without valid JobApplication must fail")
    void testInterviewForeignKeyConstraint() {
        Interview interview = Interview.builder()
                .application(null) // missing required FK
                .round(InterviewRound.HR)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .durationMinutes(30)
                .build();

        assertThatThrownBy(() -> interviewRepository.saveAndFlush(interview))
                .isInstanceOf(Exception.class);
    }

    @Test
    @DisplayName("Ownership Isolation at Query Level: User A cannot fetch User B application")
    void testOwnershipQueryIsolation() {
        User userA = createTestUser("usera@example.com");
        User userB = createTestUser("userb@example.com");

        JobApplication appA = jobApplicationRepository.save(JobApplication.builder()
                .user(userA)
                .companyName("Stripe")
                .jobTitle("Backend Engineer")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.APPLIED)
                .salary(new BigDecimal("1200000.00"))
                .build());

        Optional<JobApplication> foundByUserA = jobApplicationRepository.findByIdAndUserId(appA.getId(), userA.getId());
        Optional<JobApplication> foundByUserB = jobApplicationRepository.findByIdAndUserId(appA.getId(), userB.getId());

        assertThat(foundByUserA).isPresent();
        assertThat(foundByUserB).isEmpty();
    }

    @Test
    @DisplayName("Database-Level Pagination & Sorting on Composite Indexes")
    void testPaginationAndSorting() {
        User user = createTestUser("paging@example.com");

        for (int i = 1; i <= 15; i++) {
            jobApplicationRepository.save(JobApplication.builder()
                    .user(user)
                    .companyName("Company " + i)
                    .jobTitle("Engineer " + i)
                    .appliedDate(LocalDate.now().minusDays(i))
                    .status(ApplicationStatus.APPLIED)
                    .build());
        }

        Page<JobApplication> page1 = jobApplicationRepository.findByUserId(
                user.getId(),
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt"))
        );

        assertThat(page1.getTotalElements()).isEqualTo(15);
        assertThat(page1.getTotalPages()).isEqualTo(2);
        assertThat(page1.getNumberOfElements()).isEqualTo(10);
        assertThat(page1.isFirst()).isTrue();
        assertThat(page1.isLast()).isFalse();

        Page<JobApplication> page2 = jobApplicationRepository.findByUserId(
                user.getId(),
                PageRequest.of(1, 10, Sort.by(Sort.Direction.DESC, "createdAt"))
        );

        assertThat(page2.getNumberOfElements()).isEqualTo(5);
        assertThat(page2.isLast()).isTrue();
    }

    @Test
    @Transactional
    @DisplayName("Atomic Status Transition & History Logging")
    void testAtomicStatusTransitionAndHistory() {
        User user = createTestUser("transition@example.com");

        JobApplication app = jobApplicationRepository.save(JobApplication.builder()
                .user(user)
                .companyName("Apple")
                .jobTitle("iOS Engineer")
                .appliedDate(LocalDate.now())
                .status(ApplicationStatus.APPLIED)
                .build());

        applicationPipelineService.updateStatus(app.getId(), ApplicationStatus.WITHDRAWN, user.getEmail());

        JobApplication updatedApp = jobApplicationRepository.findById(app.getId()).orElseThrow();
        assertThat(updatedApp.getStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);

        var history = applicationStatusHistoryRepository.findByApplicationIdOrderByChangedAtAsc(app.getId());
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getPreviousStatus()).isEqualTo(ApplicationStatus.APPLIED);
        assertThat(history.get(0).getNewStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
        assertThat(history.get(0).getChangedBy().getEmail()).isEqualTo(user.getEmail());
    }
}
