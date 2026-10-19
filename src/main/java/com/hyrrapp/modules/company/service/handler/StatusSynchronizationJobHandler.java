package com.hyrrapp.modules.company.service.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.company.entity.CompanyVerificationCase;
import com.hyrrapp.modules.company.entity.VerificationBackgroundJob;
import com.hyrrapp.modules.company.entity.VerificationCaseStatus;
import com.hyrrapp.modules.company.entity.VerificationJobType;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.service.CompanyVerificationStatusSynchronizationService;
import com.hyrrapp.modules.company.service.VerificationJobHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class StatusSynchronizationJobHandler implements VerificationJobHandler {

    private final CompanyVerificationStatusSynchronizationService syncService;
    private final CompanyVerificationCaseRepository caseRepository;
    private final ObjectMapper objectMapper;

    @Override
    public boolean supports(VerificationJobType type) {
        return type == VerificationJobType.STATUS_SYNCHRONIZATION;
    }

    @Override
    public void handle(VerificationBackgroundJob job) throws Exception {
        log.info("Executing background status synchronization for job {}", job.getJobId());

        Long caseId = null;
        if (job.getReferenceId() != null) {
            try {
                caseId = Long.parseLong(job.getReferenceId());
            } catch (NumberFormatException ignored) {}
        }

        CompanyVerificationCase vCase = null;
        if (caseId != null) {
            vCase = caseRepository.findById(caseId).orElse(null);
        } else if (job.getCompanyId() != null) {
            vCase = caseRepository.findByCompanyId(job.getCompanyId()).orElse(null);
        }

        if (vCase == null) {
            log.warn("Status synchronization job {} target case not found. Marking done.", job.getJobId());
            return;
        }

        VerificationCaseStatus targetStatus = vCase.getStatus();
        String actor = "BackgroundWorker";
        String reason = "Asynchronous status synchronization";

        if (job.getPayloadJson() != null && !job.getPayloadJson().isBlank()) {
            try {
                Map<?, ?> map = objectMapper.readValue(job.getPayloadJson(), Map.class);
                if (map.containsKey("targetStatus")) {
                    targetStatus = VerificationCaseStatus.valueOf(map.get("targetStatus").toString());
                }
                if (map.containsKey("actor")) {
                    actor = map.get("actor").toString();
                }
                if (map.containsKey("reason")) {
                    reason = map.get("reason").toString();
                }
            } catch (Exception ex) {
                log.warn("Failed to parse status sync payload: {}", ex.getMessage());
            }
        }

        syncService.synchronizeStatus(vCase, targetStatus, actor, reason, Map.of("jobId", job.getJobId()));
        log.info("Successfully executed status synchronization for case {} via job {}", vCase.getId(), job.getJobId());
    }
}
