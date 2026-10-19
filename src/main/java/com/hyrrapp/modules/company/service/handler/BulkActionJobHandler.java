package com.hyrrapp.modules.company.service.handler;

import com.hyrrapp.modules.company.entity.VerificationBackgroundJob;
import com.hyrrapp.modules.company.entity.VerificationBulkOperation;
import com.hyrrapp.modules.company.entity.VerificationBulkOperationStatus;
import com.hyrrapp.modules.company.entity.VerificationJobType;
import com.hyrrapp.modules.company.repository.VerificationBulkOperationRepository;
import com.hyrrapp.modules.company.service.VerificationJobHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class BulkActionJobHandler implements VerificationJobHandler {

    private final VerificationBulkOperationRepository bulkOperationRepository;

    @Override
    public boolean supports(VerificationJobType type) {
        return type == VerificationJobType.BULK_ACTION_EXECUTION;
    }

    @Override
    public void handle(VerificationBackgroundJob job) throws Exception {
        log.info("Executing background bulk action handler for job {}", job.getJobId());

        String opId = job.getReferenceId();
        if (opId == null || opId.isBlank()) {
            log.warn("Bulk action job {} has no operation reference ID. Skipping.", job.getJobId());
            return;
        }

        Optional<VerificationBulkOperation> opOpt = bulkOperationRepository.findByOperationId(opId);
        if (opOpt.isEmpty()) {
            log.warn("Bulk operation {} referenced by job {} not found.", opId, job.getJobId());
            return;
        }

        VerificationBulkOperation op = opOpt.get();
        if (op.getStatus() == VerificationBulkOperationStatus.COMPLETED) {
            log.info("Bulk operation {} is already marked COMPLETED.", opId);
            return;
        }

        // If the operation is still in processing, finalize item counts
        log.info("Bulk operation {} processed items: {} / {}", opId, op.getProcessedItems(), op.getTotalItems());
    }
}
