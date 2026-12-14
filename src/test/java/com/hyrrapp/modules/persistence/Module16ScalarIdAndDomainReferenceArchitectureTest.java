package com.hyrrapp.modules.persistence;

import com.hyrrapp.common.persistence.PostgresTestEnvironment;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.jobs.form.document.FormSnapshot;
import com.hyrrapp.modules.jobs.form.document.FormVersionSnapshot;
import com.hyrrapp.modules.user.entity.*;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.OneToMany;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 16: Scalar IDs & Domain Reference Refactor Architecture Test")
public class Module16ScalarIdAndDomainReferenceArchitectureTest {

    @Nested
    @DisplayName("1. Cross-Domain Cascade Severance & JobApplication Refactor")
    class JobApplicationRefactorTests {

        @Test
        @DisplayName("JobApplication must NOT declare cross-domain @OneToMany interviews collection with CascadeType.ALL")
        void testInterviewsCascadeSeveredFromJobApplication() {
            Field[] fields = JobApplication.class.getDeclaredFields();
            boolean hasInterviewsCollection = Arrays.stream(fields)
                    .anyMatch(f -> f.getName().equals("interviews") && f.isAnnotationPresent(OneToMany.class));

            assertFalse(hasInterviewsCollection,
                    "JobApplication must NOT have @OneToMany interviews collection; cross-domain cascade hazard severed in Module 16");
        }

        @Test
        @DisplayName("JobApplication preserves domain-local @OneToMany collections (statusHistory, evaluations)")
        void testDomainLocalCollectionsPreserved() throws NoSuchFieldException {
            Field statusHistory = JobApplication.class.getDeclaredField("statusHistory");
            assertTrue(statusHistory.isAnnotationPresent(OneToMany.class));
            assertThat(statusHistory.getAnnotation(OneToMany.class).mappedBy()).isEqualTo("application");

            Field evaluations = JobApplication.class.getDeclaredField("evaluations");
            assertTrue(evaluations.isAnnotationPresent(OneToMany.class));
            assertThat(evaluations.getAnnotation(OneToMany.class).mappedBy()).isEqualTo("application");
        }

        @Test
        @DisplayName("JobApplication provides canonical scalar ID accessors")
        void testJobApplicationScalarIdAccessors() throws NoSuchMethodException {
            Method getUserId = JobApplication.class.getMethod("getUserId");
            assertThat(getUserId.getReturnType()).isEqualTo(Long.class);

            Method getJobId = JobApplication.class.getMethod("getJobId");
            assertThat(getJobId.getReturnType()).isEqualTo(Long.class);

            Method getCompanyId = JobApplication.class.getMethod("getCompanyId");
            assertThat(getCompanyId.getReturnType()).isEqualTo(Long.class);

            Method getResumeDocumentId = JobApplication.class.getMethod("getResumeDocumentId");
            assertThat(getResumeDocumentId.getReturnType()).isEqualTo(Long.class);

            Method getFormVersionId = JobApplication.class.getMethod("getFormVersionId");
            assertThat(getFormVersionId.getReturnType()).isEqualTo(Long.class);
        }

        @Test
        @DisplayName("JobApplication declares scalar user_id column mapping")
        void testJobApplicationUserIdColumn() throws NoSuchFieldException {
            Field userIdField = JobApplication.class.getDeclaredField("userId");
            assertThat(userIdField.getType()).isEqualTo(Long.class);
            assertTrue(userIdField.isAnnotationPresent(Column.class));
            assertThat(userIdField.getAnnotation(Column.class).name()).isEqualTo("user_id");
        }
    }

    @Nested
    @DisplayName("2. Interview Domain Scalar Identifier Refactor")
    class InterviewRefactorTests {

        @Test
        @DisplayName("Interview entity provides canonical scalar applicationId accessor")
        void testInterviewApplicationIdAccessor() throws NoSuchMethodException {
            Method getApplicationId = Interview.class.getMethod("getApplicationId");
            assertThat(getApplicationId.getReturnType()).isEqualTo(Long.class);
        }

        @Test
        @DisplayName("Interview entity declares scalar application_id column mapping")
        void testInterviewApplicationIdColumn() throws NoSuchFieldException {
            Field appField = Interview.class.getDeclaredField("applicationId");
            assertThat(appField.getType()).isEqualTo(Long.class);
            assertTrue(appField.isAnnotationPresent(Column.class));
            assertThat(appField.getAnnotation(Column.class).name()).isEqualTo("application_id");
        }

        @Test
        @DisplayName("Interview scalar ID accessor resolves correctly from entity or scalar field")
        void testInterviewScalarIdResolution() {
            Interview iv = new Interview();
            assertNull(iv.getApplicationId());

            JobApplication app = JobApplication.builder().id(999L).build();
            iv.setApplication(app);
            assertThat(iv.getApplicationId()).isEqualTo(999L);
        }
    }

    @Nested
    @DisplayName("3. CompanyMember Domain Scalar Identifier Refactor")
    class CompanyMemberRefactorTests {

        @Test
        @DisplayName("CompanyMember provides canonical scalar ID accessors")
        void testCompanyMemberScalarIdAccessors() throws NoSuchMethodException {
            Method getUserId = CompanyMember.class.getMethod("getUserId");
            assertThat(getUserId.getReturnType()).isEqualTo(Long.class);

            Method getCompanyId = CompanyMember.class.getMethod("getCompanyId");
            assertThat(getCompanyId.getReturnType()).isEqualTo(Long.class);

            Method getInvitedByUserId = CompanyMember.class.getMethod("getInvitedByUserId");
            assertThat(getInvitedByUserId.getReturnType()).isEqualTo(Long.class);

            Method getRemovedByUserId = CompanyMember.class.getMethod("getRemovedByUserId");
            assertThat(getRemovedByUserId.getReturnType()).isEqualTo(Long.class);
        }

        @Test
        @DisplayName("CompanyMember declares scalar column mappings")
        void testCompanyMemberScalarColumns() throws NoSuchFieldException {
            Field userField = CompanyMember.class.getDeclaredField("userId");
            assertThat(userField.getType()).isEqualTo(Long.class);
            assertThat(userField.getAnnotation(Column.class).name()).isEqualTo("user_id");

            Field compField = CompanyMember.class.getDeclaredField("companyId");
            assertThat(compField.getType()).isEqualTo(Long.class);
            assertThat(compField.getAnnotation(Column.class).name()).isEqualTo("company_id");

            Field invitedField = CompanyMember.class.getDeclaredField("invitedByUserId");
            assertThat(invitedField.getType()).isEqualTo(Long.class);
            assertThat(invitedField.getAnnotation(Column.class).name()).isEqualTo("invited_by_user_id");
        }

        @Test
        @DisplayName("CompanyMember preserves domain-local reportsTo association")
        void testReportsToAssociationPreserved() throws NoSuchFieldException {
            Field reportsTo = CompanyMember.class.getDeclaredField("reportsTo");
            assertThat(reportsTo.getType()).isEqualTo(CompanyMember.class);
        }
    }

    @Nested
    @DisplayName("4. Profile Domain Scalar Identifier Refactor")
    class ProfileRefactorTests {

        @Test
        @DisplayName("UserProfile, UserExperience, UserSkill, UserEducation, UserDocument provide scalar getUserId()")
        void testProfileEntitiesProvideScalarUserId() throws NoSuchMethodException {
            assertThat(UserProfile.class.getMethod("getUserId").getReturnType()).isEqualTo(Long.class);
            assertThat(UserExperience.class.getMethod("getUserId").getReturnType()).isEqualTo(Long.class);
            assertThat(UserSkill.class.getMethod("getUserId").getReturnType()).isEqualTo(Long.class);
            assertThat(UserEducation.class.getMethod("getUserId").getReturnType()).isEqualTo(Long.class);
            assertThat(UserDocument.class.getMethod("getUserId").getReturnType()).isEqualTo(Long.class);
        }

        @Test
        @DisplayName("UserSkill preserves domain-local Skill association")
        void testUserSkillLocalAssociationPreserved() throws NoSuchFieldException {
            Field skillField = UserSkill.class.getDeclaredField("skill");
            assertThat(skillField.getType()).isEqualTo(Skill.class);
        }
    }

    @Nested
    @DisplayName("5. Dynamic Job Form Engine Safety Invariants")
    class DynamicJobFormSafetyTests {

        @Test
        @DisplayName("FormSnapshot uses scalar companyId and jobId without JPA entity joins")
        void testJobFormScalarReferences() throws NoSuchFieldException, NoSuchMethodException {
            Field compField = FormSnapshot.class.getDeclaredField("companyId");
            assertThat(compField.getType()).isEqualTo(Long.class);
            assertThat(compField.getAnnotation(Column.class).name()).isEqualTo("company_id");

            Field jobField = FormSnapshot.class.getDeclaredField("jobId");
            assertThat(jobField.getType()).isEqualTo(Long.class);
            assertThat(jobField.getAnnotation(Column.class).name()).isEqualTo("job_id");

            assertThat(FormSnapshot.class.getMethod("getCompanyId").getReturnType()).isEqualTo(Long.class);
            assertThat(FormSnapshot.class.getMethod("getJobId").getReturnType()).isEqualTo(Long.class);
        }

        @Test
        @DisplayName("FormVersionSnapshot uses scalar formId and stores immutable schemaJson")
        void testJobFormVersionScalarReferences() throws NoSuchFieldException, NoSuchMethodException {
            Field formField = FormVersionSnapshot.class.getDeclaredField("formId");
            assertThat(formField.getType()).isEqualTo(Long.class);
            assertThat(formField.getAnnotation(Column.class).name()).isEqualTo("form_id");

            Field schemaJson = FormVersionSnapshot.class.getDeclaredField("schemaJson");
            assertThat(schemaJson.getType()).isEqualTo(String.class);

            assertThat(FormVersionSnapshot.class.getMethod("getFormId").getReturnType()).isEqualTo(Long.class);
            assertThat(FormVersionSnapshot.class.getMethod("getSchemaJson").getReturnType()).isEqualTo(String.class);
        }

        @Test
        @DisplayName("JobApplication stores scalar formVersionId and formAnswersJson snapshot")
        void testJobApplicationFormSnapshots() throws NoSuchFieldException, NoSuchMethodException {
            Field verField = JobApplication.class.getDeclaredField("formVersionId");
            assertThat(verField.getType()).isEqualTo(Long.class);
            assertThat(verField.getAnnotation(Column.class).name()).isEqualTo("form_version_id");

            Field answersField = JobApplication.class.getDeclaredField("formAnswersJson");
            assertThat(answersField.getType()).isEqualTo(String.class);

            assertThat(JobApplication.class.getMethod("getFormVersionId").getReturnType()).isEqualTo(Long.class);
            assertThat(JobApplication.class.getMethod("getFormAnswersJson").getReturnType()).isEqualTo(String.class);
        }
    }

    @Nested
    @DisplayName("6. Database Safety Gate & Port 5432 Protection")
    class DatabaseSafetyGateTests {

        @Test
        @DisplayName("Host PostgreSQL on port 5432 is strictly blocked by PostgresTestEnvironment")
        void testHostPort5432Blocked() {
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5432/careertrack"));
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://127.0.0.1:5432/hyrrapp"));
            assertTrue(PostgresTestEnvironment.isUnsafeHostDatabase("jdbc:postgresql://localhost:5432/hyrrapp_services"));
        }
    }
}
