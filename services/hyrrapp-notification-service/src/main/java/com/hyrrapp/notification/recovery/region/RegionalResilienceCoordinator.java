package com.hyrrapp.notification.recovery.region;

public interface RegionalResilienceCoordinator {

    RegionalStatusDto getRegionalStatus();

    FailoverPreflightCheckDto executePreflightCheck(String targetRegionId);

    RegionalFailoverResultDto executeFailover(RegionalFailoverCommand command);

    RegionalFailoverResultDto fenceRegion(FencingCommand command);

    RegionalFailoverResultDto executeFailback(RegionalFailoverCommand command);

    RtoRpoAssessmentDto getRtoRpoAssessment();

    boolean hasWriterAuthority();
}

