package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.referral.credits.dto.ExecuteCreditMigrationRequest;
import com.hyrrapp.modules.referral.credits.dto.ReferralCreditMigrationExceptionDto;
import com.hyrrapp.modules.referral.credits.dto.ReferralCreditMigrationRunDto;
import com.hyrrapp.modules.referral.credits.dto.ResolveCreditMigrationExceptionRequest;
import com.hyrrapp.modules.referral.credits.enums.MigrationExceptionResolutionStatus;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface ReferralCreditMigrationVerificationService {

    ReferralCreditMigrationRunDto executeMigrationAndVerification(
            ExecuteCreditMigrationRequest request,
            Authentication authentication
    );

    ReferralCreditMigrationRunDto getMigrationRun(
            String runReference,
            Authentication authentication
    );

    List<ReferralCreditMigrationRunDto> listMigrationRuns(
            Long companyId,
            Authentication authentication
    );

    List<ReferralCreditMigrationExceptionDto> listMigrationExceptions(
            Long companyId,
            MigrationExceptionResolutionStatus statusFilter,
            Authentication authentication
    );

    ReferralCreditMigrationExceptionDto resolveMigrationException(
            String exceptionReference,
            ResolveCreditMigrationExceptionRequest request,
            Authentication authentication
    );
}

