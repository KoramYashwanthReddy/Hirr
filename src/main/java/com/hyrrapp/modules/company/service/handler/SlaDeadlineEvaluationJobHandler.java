package com.hyrrapp.modules.company.service.handler;

import com.hyrrapp.modules.company.entity.VerificationBackgroundJob;
import com.hyrrapp.modules.company.entity.VerificationJobType;
import com.hyrrapp.modules.company.service.VerificationJobHandler;
import com.hyrrapp.modules.company.service.VerificationSlaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class SlaDeadlineEvaluationJobHandler implements VerificationJobHandler {

    private final VerificationSlaService slaService;

    @Override
    public boolean supports(VerificationJobType type) {
        return type == VerificationJobType.SLA_DEADLINE_EVALUATION;
    }

    @Override
    public void handle(VerificationBackgroundJob job) throws Exception {
        log.info("Executing background SLA deadline evaluation for job {}", job.getJobId());
        int evaluated = slaService.evaluateSlaForActiveCases();
        log.info("SLA evaluation completed via job {}: {} cases evaluated/escalated", job.getJobId(), evaluated);
    }
}
