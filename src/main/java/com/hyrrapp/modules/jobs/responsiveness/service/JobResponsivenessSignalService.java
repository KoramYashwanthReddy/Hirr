package com.hyrrapp.modules.jobs.responsiveness.service;

import com.hyrrapp.modules.jobs.responsiveness.dto.HistoricalResponsivenessEvidenceDto;
import com.hyrrapp.modules.jobs.responsiveness.dto.JobResponsivenessSignalDto;
import com.hyrrapp.modules.jobs.responsiveness.entity.RecruiterResponseCommitment;

public interface JobResponsivenessSignalService {

    JobResponsivenessSignalDto resolveJobResponsivenessSignal(Long jobId);

    default JobResponsivenessSignalDto resolveJobSignal(Long jobId) {
        return resolveJobResponsivenessSignal(jobId);
    }

    JobResponsivenessSignalDto resolveCompanyResponsivenessSignal(Long companyId);

    HistoricalResponsivenessEvidenceDto computeHistoricalEvidence(Long companyId, Long jobId, RecruiterResponseCommitment activeCommitment);

    com.hyrrapp.modules.jobs.responsiveness.dto.ResponsivenessMeasurementDetailDto getDetailedMeasurement(Long jobId, Long companyId);
}
