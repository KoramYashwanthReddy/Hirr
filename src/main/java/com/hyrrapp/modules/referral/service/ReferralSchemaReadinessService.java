package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;

import java.util.List;

public interface ReferralSchemaReadinessService {

    ReferralSchemaStatusDto getSchemaStatus();

    List<ReferralTableMetadataDto> getManagedTables();

    List<ReferralMigrationHistoryDto> getMigrationHistory();

    ReferralSchemaValidationResultDto validateSchema();
}

