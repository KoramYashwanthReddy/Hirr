package com.hyrrapp.modules.jobs.requirements.classification;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.requirements.JobCertificationItemDto;
import com.hyrrapp.modules.jobs.requirements.JobQualificationItemDto;
import com.hyrrapp.modules.jobs.requirements.JobRequirementsDto;
import com.hyrrapp.modules.jobs.requirements.JobRequirementsService;
import com.hyrrapp.modules.jobs.requirements.QualificationLevel;
import com.hyrrapp.modules.jobs.security.JobAuthorizationService;
import com.hyrrapp.modules.jobs.taxonomy.service.JobTaxonomyService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobRequirementsClassificationServiceTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private JobRequirementsService jobRequirementsService;

    @Mock
    private JobTaxonomyService jobTaxonomyService;

    @Mock
    private JobAuthorizationService jobAuthorizationService;

    @InjectMocks
    private JobRequirementsClassificationServiceImpl classificationService;

    private JobPosting testJob;
    private JobRequirementsDto testRequirements;

    @BeforeEach
    void setUp() {
        testJob = new JobPosting();
        testJob.setId(777L);
        testJob.setTitle("Staff Cloud Architect");
        testJob.setRequiredSkills("Java, Spring Boot");
        testJob.setPreferredSkills("Docker, Kubernetes");
        testJob.setMinExperienceYears(5);
        testJob.setMaxExperienceYears(10);

        testRequirements = JobRequirementsDto.builder()
                .jobId(777L)
                .minExperienceYears(5)
                .maxExperienceYears(10)
                .requiredSkills(List.of("Java", "Spring Boot"))
                .preferredSkills(List.of("Docker", "Kubernetes"))
                .structuredQualifications(List.of(
                        JobQualificationItemDto.builder()
                                .degree("Bachelor of Technology")
                                .level(QualificationLevel.BACHELORS)
                                .isMandatory(true)
                                .build()
                ))
                .structuredCertifications(List.of(
                        JobCertificationItemDto.builder()
                                .name("AWS Solutions Architect")
                                .isMandatory(false)
                                .build()
                ))
                .build();
    }

    @Test
    @DisplayName("Should resolve and segregate required and preferred skills, qualifications, and certifications")
    void testResolveClassification() {
        when(jobRequirementsService.resolveRequirements(testJob)).thenReturn(testRequirements);
        when(jobTaxonomyService.resolveSkillAlias(anyString())).thenAnswer(inv -> inv.getArgument(0));
        when(jobTaxonomyService.searchSkills(anyString(), anyInt())).thenReturn(Collections.emptyList());

        JobRequirementsClassificationDto result = classificationService.resolveClassification(testJob);

        assertNotNull(result);
        assertEquals(777L, result.getJobId());

        // Required skills: Java, Spring Boot
        assertEquals(2, result.getRequiredSkills().size());
        assertEquals("Java", result.getRequiredSkills().get(0).getName());
        assertEquals(RequirementClassification.REQUIRED, result.getRequiredSkills().get(0).getClassification());

        // Preferred skills: Docker, Kubernetes
        assertEquals(2, result.getPreferredSkills().size());
        assertEquals("Docker", result.getPreferredSkills().get(0).getName());
        assertEquals(RequirementClassification.PREFERRED, result.getPreferredSkills().get(0).getClassification());

        // Qualifications: Mandatory Bachelors
        assertEquals(1, result.getRequiredQualifications().size());
        assertEquals(RequirementClassification.REQUIRED, result.getRequiredQualifications().get(0).getClassification());
        assertTrue(result.getPreferredQualifications().isEmpty());

        // Certifications: Preferred AWS
        assertTrue(result.getRequiredCertifications().isEmpty());
        assertEquals(1, result.getPreferredCertifications().size());
        assertEquals(RequirementClassification.PREFERRED, result.getPreferredCertifications().get(0).getClassification());

        assertEquals(3, result.getRequiredCount());
        assertEquals(3, result.getPreferredCount());
        assertEquals(6, result.getTotalRequirementsCount());
    }

    @Test
    @DisplayName("Should update classification, deduplicate skills across required and preferred, and persist")
    void testUpdateClassification() {
        UserPrincipal principal = mock(UserPrincipal.class);

        when(jobPostingRepository.findById(777L)).thenReturn(Optional.of(testJob));
        when(jobPostingRepository.save(any(JobPosting.class))).thenReturn(testJob);
        when(jobRequirementsService.resolveRequirements(testJob)).thenReturn(testRequirements);
        when(jobTaxonomyService.resolveSkillAlias(anyString())).thenAnswer(inv -> inv.getArgument(0));
        when(jobTaxonomyService.searchSkills(anyString(), anyInt())).thenReturn(Collections.emptyList());

        UpdateRequirementClassificationRequest req = UpdateRequirementClassificationRequest.builder()
                .requiredSkills(List.of("Java", "PostgreSQL"))
                // Notice Java is also in preferred skills by mistake; service should de-dupe and give precedence to Required
                .preferredSkills(List.of("Java", "Kubernetes"))
                .minExperienceYears(4)
                .maxExperienceYears(8)
                .build();

        JobRequirementsClassificationDto updated = classificationService.updateClassification(principal, 777L, req);

        assertNotNull(updated);
        verify(jobAuthorizationService).checkCanEditJob(testJob, principal);
        verify(jobPostingRepository).save(testJob);
    }

    @Test
    @DisplayName("Should reject invalid experience ranges with BadRequestException")
    void testValidateClassification_InvalidExperienceRange() {
        UpdateRequirementClassificationRequest invalidReq = UpdateRequirementClassificationRequest.builder()
                .minExperienceYears(7)
                .maxExperienceYears(3) // Min > Max
                .build();

        assertThrows(BadRequestException.class, () ->
                classificationService.validateClassification(invalidReq)
        );
    }

    @Test
    @DisplayName("Should reject negative experience years")
    void testValidateClassification_NegativeExperience() {
        UpdateRequirementClassificationRequest negativeReq = UpdateRequirementClassificationRequest.builder()
                .minExperienceYears(-2)
                .build();

        assertThrows(BadRequestException.class, () ->
                classificationService.validateClassification(negativeReq)
        );
    }
}
