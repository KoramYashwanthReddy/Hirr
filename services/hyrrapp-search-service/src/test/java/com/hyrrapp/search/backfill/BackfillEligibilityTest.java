package com.hyrrapp.search.backfill;

import com.hyrrapp.search.document.CandidateSearchDocumentMapper;
import com.hyrrapp.search.document.CompanySearchDocumentMapper;
import com.hyrrapp.search.document.JobSearchDocumentMapper;
import com.hyrrapp.search.document.RecruitmentDocumentSearchDocumentMapper;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.CompanySearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.model.RecruitmentDocumentSearchProjection;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
import com.hyrrapp.search.repository.CompanySearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import com.hyrrapp.search.repository.RecruitmentDocumentSearchProjectionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 12: Historical Backfill Eligibility Rules Test")
class BackfillEligibilityTest {

    @Mock
    private CandidateSearchProjectionRepository candidateRepo;
    @Mock
    private JobSearchProjectionRepository jobRepo;
    @Mock
    private CompanySearchProjectionRepository companyRepo;
    @Mock
    private RecruitmentDocumentSearchProjectionRepository docRepo;

    private final CandidateSearchDocumentMapper candidateMapper = new CandidateSearchDocumentMapper();
    private final JobSearchDocumentMapper jobMapper = new JobSearchDocumentMapper();
    private final CompanySearchDocumentMapper companyMapper = new CompanySearchDocumentMapper();
    private final RecruitmentDocumentSearchDocumentMapper docMapper = new RecruitmentDocumentSearchDocumentMapper();

    @Test
    @DisplayName("Candidate eligibility: searchable and publicProfile true is eligible; otherwise ineligible")
    void testCandidateEligibility() {
        CandidateHistoricalExtractor extractor = new CandidateHistoricalExtractor(candidateRepo, candidateMapper);

        CandidateSearchProjection eligible = CandidateSearchProjection.builder()
                .id(1L)
                .userId(101L)
                .fullName("Alice Walker")
                .searchable(true)
                .publicProfile(true)
                .build();
        assertThat(extractor.isEligible(eligible)).isTrue();

        CandidateSearchProjection nonSearchable = CandidateSearchProjection.builder()
                .id(2L)
                .userId(102L)
                .fullName("Bob Smith")
                .searchable(false)
                .publicProfile(true)
                .build();
        assertThat(extractor.isEligible(nonSearchable)).isFalse();

        CandidateSearchProjection privateProfile = CandidateSearchProjection.builder()
                .id(3L)
                .userId(103L)
                .fullName("Charlie Brown")
                .searchable(true)
                .publicProfile(false)
                .build();
        assertThat(extractor.isEligible(privateProfile)).isFalse();

        CandidateSearchProjection blankName = CandidateSearchProjection.builder()
                .id(4L)
                .userId(104L)
                .fullName("   ")
                .searchable(true)
                .publicProfile(true)
                .build();
        assertThat(extractor.isEligible(blankName)).isFalse();

        assertThat(extractor.isEligible(null)).isFalse();
    }

    @Test
    @DisplayName("Job eligibility: active and internal jobs are eligible; deleted/archived/withdrawn are ineligible")
    void testJobEligibility() {
        JobHistoricalExtractor extractor = new JobHistoricalExtractor(jobRepo, jobMapper);

        JobSearchProjection active = JobSearchProjection.builder()
                .id(10L)
                .title("Senior Backend Engineer")
                .status("ACTIVE")
                .build();
        assertThat(extractor.isEligible(active)).isTrue();

        JobSearchProjection draft = JobSearchProjection.builder()
                .id(11L)
                .title("Draft Lead")
                .status("DRAFT")
                .build();
        assertThat(extractor.isEligible(draft)).isTrue();

        JobSearchProjection deleted = JobSearchProjection.builder()
                .id(12L)
                .title("Deleted Post")
                .status("DELETED")
                .build();
        assertThat(extractor.isEligible(deleted)).isFalse();

        JobSearchProjection archived = JobSearchProjection.builder()
                .id(13L)
                .title("Archived Post")
                .status("ARCHIVED")
                .build();
        assertThat(extractor.isEligible(archived)).isFalse();

        JobSearchProjection withdrawn = JobSearchProjection.builder()
                .id(14L)
                .title("Withdrawn Role")
                .status("WITHDRAWN")
                .build();
        assertThat(extractor.isEligible(withdrawn)).isFalse();

        JobSearchProjection blankTitle = JobSearchProjection.builder()
                .id(15L)
                .title("")
                .status("ACTIVE")
                .build();
        assertThat(extractor.isEligible(blankTitle)).isFalse();

        assertThat(extractor.isEligible(null)).isFalse();
    }

    @Test
    @DisplayName("Company eligibility: active and pending companies eligible; deleted/archived are ineligible")
    void testCompanyEligibility() {
        CompanyHistoricalExtractor extractor = new CompanyHistoricalExtractor(companyRepo, companyMapper);

        CompanySearchProjection active = CompanySearchProjection.builder()
                .id(20L)
                .name("Acme Corp")
                .status("ACTIVE")
                .build();
        assertThat(extractor.isEligible(active)).isTrue();

        CompanySearchProjection deleted = CompanySearchProjection.builder()
                .id(21L)
                .name("Old Corp")
                .status("DELETED")
                .build();
        assertThat(extractor.isEligible(deleted)).isFalse();

        CompanySearchProjection archived = CompanySearchProjection.builder()
                .id(22L)
                .name("Archived Corp")
                .status("ARCHIVED")
                .build();
        assertThat(extractor.isEligible(archived)).isFalse();

        CompanySearchProjection blankName = CompanySearchProjection.builder()
                .id(23L)
                .name("  ")
                .status("ACTIVE")
                .build();
        assertThat(extractor.isEligible(blankName)).isFalse();

        assertThat(extractor.isEligible(null)).isFalse();
    }

    @Test
    @DisplayName("Recruitment document eligibility: active documents are eligible; inactive/soft-deleted are ineligible")
    void testDocumentEligibility() {
        RecruitmentDocumentHistoricalExtractor extractor = new RecruitmentDocumentHistoricalExtractor(docRepo, docMapper);

        RecruitmentDocumentSearchProjection active = RecruitmentDocumentSearchProjection.builder()
                .id(30L)
                .title("Offer Letter")
                .isActive(true)
                .build();
        assertThat(extractor.isEligible(active)).isTrue();

        RecruitmentDocumentSearchProjection inactive = RecruitmentDocumentSearchProjection.builder()
                .id(31L)
                .title("Outdated Resume")
                .isActive(false)
                .build();
        assertThat(extractor.isEligible(inactive)).isFalse();

        RecruitmentDocumentSearchProjection blankTitle = RecruitmentDocumentSearchProjection.builder()
                .id(32L)
                .title(" ")
                .isActive(true)
                .build();
        assertThat(extractor.isEligible(blankTitle)).isFalse();

        assertThat(extractor.isEligible(null)).isFalse();
    }
}

