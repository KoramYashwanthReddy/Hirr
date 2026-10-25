package com.hyrrapp.common.cutover;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Encapsulates the multi-dimensional cutover readiness assessment for a candidate service.
 */
public class ServiceCutoverAssessment {

    private final String serviceName;
    private final String businessResponsibility;
    private final String sourceLocation;
    private final String targetRoutePrefix;
    private final List<CutoverPrerequisite> prerequisites = new ArrayList<>();

    private boolean independentBuildVerified;
    private boolean independentStartupVerified;
    private boolean runtimeConfigurationValid;
    private boolean securityParityVerified;
    private boolean tenantIsolationVerified;
    private boolean apiCompatibilityVerified;
    private boolean serviceOwnedDataVerified;
    private boolean databaseMigrationSafe;
    private boolean rollbackPlanTested;
    private boolean performanceAccepted;
    private boolean observabilityConfigured;
    private boolean disasterRecoveryVerified;
    private boolean humanCutoverApproved;
    private String databaseTargetPort;
    private CutoverGateVerdict gateVerdict = CutoverGateVerdict.BLOCKED;
    private String verdictJustification = "Unassessed";
    private Instant assessmentTimestamp = Instant.now();

    public ServiceCutoverAssessment(String serviceName, String businessResponsibility, String sourceLocation, String targetRoutePrefix) {
        this.serviceName = Objects.requireNonNull(serviceName, "serviceName must not be null");
        this.businessResponsibility = Objects.requireNonNull(businessResponsibility, "businessResponsibility must not be null");
        this.sourceLocation = Objects.requireNonNull(sourceLocation, "sourceLocation must not be null");
        this.targetRoutePrefix = Objects.requireNonNull(targetRoutePrefix, "targetRoutePrefix must not be null");
    }

    public void addPrerequisite(CutoverPrerequisite prerequisite) {
        this.prerequisites.add(Objects.requireNonNull(prerequisite, "prerequisite must not be null"));
    }

    public List<CutoverPrerequisite> getPrerequisites() {
        return Collections.unmodifiableList(prerequisites);
    }

    // Getters and Setters

    public String getServiceName() {
        return serviceName;
    }

    public String getBusinessResponsibility() {
        return businessResponsibility;
    }

    public String getSourceLocation() {
        return sourceLocation;
    }

    public String getTargetRoutePrefix() {
        return targetRoutePrefix;
    }

    public boolean isIndependentBuildVerified() {
        return independentBuildVerified;
    }

    public void setIndependentBuildVerified(boolean independentBuildVerified) {
        this.independentBuildVerified = independentBuildVerified;
    }

    public boolean isIndependentStartupVerified() {
        return independentStartupVerified;
    }

    public void setIndependentStartupVerified(boolean independentStartupVerified) {
        this.independentStartupVerified = independentStartupVerified;
    }

    public boolean isRuntimeConfigurationValid() {
        return runtimeConfigurationValid;
    }

    public void setRuntimeConfigurationValid(boolean runtimeConfigurationValid) {
        this.runtimeConfigurationValid = runtimeConfigurationValid;
    }

    public boolean isSecurityParityVerified() {
        return securityParityVerified;
    }

    public void setSecurityParityVerified(boolean securityParityVerified) {
        this.securityParityVerified = securityParityVerified;
    }

    public boolean isTenantIsolationVerified() {
        return tenantIsolationVerified;
    }

    public void setTenantIsolationVerified(boolean tenantIsolationVerified) {
        this.tenantIsolationVerified = tenantIsolationVerified;
    }

    public boolean isApiCompatibilityVerified() {
        return apiCompatibilityVerified;
    }

    public void setApiCompatibilityVerified(boolean apiCompatibilityVerified) {
        this.apiCompatibilityVerified = apiCompatibilityVerified;
    }

    public boolean isServiceOwnedDataVerified() {
        return serviceOwnedDataVerified;
    }

    public void setServiceOwnedDataVerified(boolean serviceOwnedDataVerified) {
        this.serviceOwnedDataVerified = serviceOwnedDataVerified;
    }

    public boolean isDatabaseMigrationSafe() {
        return databaseMigrationSafe;
    }

    public void setDatabaseMigrationSafe(boolean databaseMigrationSafe) {
        this.databaseMigrationSafe = databaseMigrationSafe;
    }

    public boolean isRollbackPlanTested() {
        return rollbackPlanTested;
    }

    public void setRollbackPlanTested(boolean rollbackPlanTested) {
        this.rollbackPlanTested = rollbackPlanTested;
    }

    public boolean isPerformanceAccepted() {
        return performanceAccepted;
    }

    public void setPerformanceAccepted(boolean performanceAccepted) {
        this.performanceAccepted = performanceAccepted;
    }

    public boolean isObservabilityConfigured() {
        return observabilityConfigured;
    }

    public void setObservabilityConfigured(boolean observabilityConfigured) {
        this.observabilityConfigured = observabilityConfigured;
    }

    public boolean isDisasterRecoveryVerified() {
        return disasterRecoveryVerified;
    }

    public void setDisasterRecoveryVerified(boolean disasterRecoveryVerified) {
        this.disasterRecoveryVerified = disasterRecoveryVerified;
    }

    public boolean isHumanCutoverApproved() {
        return humanCutoverApproved;
    }

    public void setHumanCutoverApproved(boolean humanCutoverApproved) {
        this.humanCutoverApproved = humanCutoverApproved;
    }

    public String getDatabaseTargetPort() {
        return databaseTargetPort;
    }

    public void setDatabaseTargetPort(String databaseTargetPort) {
        this.databaseTargetPort = databaseTargetPort;
    }

    public CutoverGateVerdict getGateVerdict() {
        return gateVerdict;
    }

    public void setGateVerdict(CutoverGateVerdict gateVerdict) {
        this.gateVerdict = gateVerdict;
    }

    public String getVerdictJustification() {
        return verdictJustification;
    }

    public void setVerdictJustification(String verdictJustification) {
        this.verdictJustification = verdictJustification;
    }

    public Instant getAssessmentTimestamp() {
        return assessmentTimestamp;
    }

    public void setAssessmentTimestamp(Instant assessmentTimestamp) {
        this.assessmentTimestamp = assessmentTimestamp;
    }
}
