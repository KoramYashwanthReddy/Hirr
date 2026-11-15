package com.hyrrapp.common.supplychain.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.supplychain.dto.*;
import com.hyrrapp.common.supplychain.entity.*;
import com.hyrrapp.common.supplychain.repository.*;
import com.hyrrapp.common.supplychain.service.SupplyChainSecurityService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupplyChainSecurityServiceImpl implements SupplyChainSecurityService {

    private final DependencyInventoryRepository dependencyInventoryRepository;
    private final DependencyVulnerabilityRepository dependencyVulnerabilityRepository;
    private final VulnerabilityExceptionRepository vulnerabilityExceptionRepository;
    private final SbomMetadataRepository sbomMetadataRepository;
    private final SupplyChainAuditLedgerRepository auditLedgerRepository;
    private final ObjectMapper objectMapper;

    private SupplyChainCatalogDto cachedCatalog;

    @PostConstruct
    public void init() {
        loadCatalogFromJson();
    }

    private void loadCatalogFromJson() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/software-supply-chain-dependency-vulnerability-catalog.json");
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    Map<String, Object> root = objectMapper.readValue(is, new TypeReference<Map<String, Object>>() {});
                    @SuppressWarnings("unchecked")
                    Map<String, Object> module = (Map<String, Object>) root.get("module");
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> invariants = (List<Map<String, Object>>) root.get("invariants");
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> ecosystems = (List<Map<String, Object>>) root.get("ecosystems");
                    @SuppressWarnings("unchecked")
                    List<String> states = (List<String>) root.get("vulnerabilityLifecycleStates");
                    @SuppressWarnings("unchecked")
                    Map<String, Object> slaDays = (Map<String, Object>) root.get("remediationSlaDays");
                    @SuppressWarnings("unchecked")
                    Map<String, Object> licensePolicy = (Map<String, Object>) root.get("licensePolicy");

                    this.cachedCatalog = SupplyChainCatalogDto.builder()
                            .system((String) root.get("system"))
                            .phase((Integer) root.get("phase"))
                            .moduleCode(module != null ? (String) module.get("code") : "MODULE-124")
                            .moduleName(module != null ? (String) module.get("name") : "Supply-Chain Security")
                            .invariants(invariants != null ? invariants : List.of())
                            .ecosystems(ecosystems != null ? ecosystems : List.of())
                            .vulnerabilityLifecycleStates(states != null ? states : List.of())
                            .remediationSlaDays(slaDays != null ? slaDays : Map.of())
                            .licensePolicy(licensePolicy != null ? licensePolicy : Map.of())
                            .build();
                    log.info("Loaded Supply Chain Catalog for {}", cachedCatalog.getModuleCode());
                }
            }
        } catch (Exception e) {
            log.warn("Could not load supply chain catalog JSON: {}", e.getMessage());
            this.cachedCatalog = SupplyChainCatalogDto.builder()
                    .system("HirrApp Ultimate Enterprise Support Platform")
                    .phase(25)
                    .moduleCode("MODULE-124")
                    .moduleName("Software Supply-Chain Security & Dependency Vulnerability Management")
                    .invariants(List.of())
                    .ecosystems(List.of())
                    .vulnerabilityLifecycleStates(List.of("DETECTED", "TRIAGED", "CONFIRMED", "FIXED"))
                    .remediationSlaDays(Map.of())
                    .licensePolicy(Map.of())
                    .build();
        }
    }

    @Override
    public SupplyChainCatalogDto getCatalog() {
        if (cachedCatalog == null) {
            loadCatalogFromJson();
        }
        return cachedCatalog;
    }

    @Override
    public SupplyChainSummaryDto getSummary() {
        List<DependencyInventoryEntity> dependencies = dependencyInventoryRepository.findAll();
        List<DependencyVulnerabilityEntity> vulnerabilities = dependencyVulnerabilityRepository.findAll();
        List<VulnerabilityExceptionEntity> activeExceptions = vulnerabilityExceptionRepository.findByIsActive(true);

        int totalDeps = dependencies.size();
        long mavenDeps = dependencies.stream().filter(d -> "MAVEN".equalsIgnoreCase(d.getEcosystem())).count();
        long npmDeps = dependencies.stream().filter(d -> "NPM".equalsIgnoreCase(d.getEcosystem())).count();

        int totalVulns = vulnerabilities.size();
        long criticalCount = vulnerabilities.stream().filter(v -> "CRITICAL".equalsIgnoreCase(v.getSeverity())).count();
        long highCount = vulnerabilities.stream().filter(v -> "HIGH".equalsIgnoreCase(v.getSeverity())).count();
        long mediumCount = vulnerabilities.stream().filter(v -> "MEDIUM".equalsIgnoreCase(v.getSeverity())).count();
        long lowCount = vulnerabilities.stream().filter(v -> "LOW".equalsIgnoreCase(v.getSeverity())).count();
        long pendingTriage = vulnerabilities.stream().filter(v -> "DETECTED".equalsIgnoreCase(v.getStatus())).count();

        // Calculate active unmitigated/unexcepted penalty
        Set<String> exceptedVulnIds = activeExceptions.stream()
                .map(VulnerabilityExceptionEntity::getVulnerabilityId)
                .collect(Collectors.toSet());

        long unexceptedCritical = vulnerabilities.stream()
                .filter(v -> "CRITICAL".equalsIgnoreCase(v.getSeverity()) && !exceptedVulnIds.contains(v.getVulnerabilityId()) && !"FIXED".equalsIgnoreCase(v.getStatus()) && !"FALSE_POSITIVE".equalsIgnoreCase(v.getStatus()))
                .count();
        long unexceptedHigh = vulnerabilities.stream()
                .filter(v -> "HIGH".equalsIgnoreCase(v.getSeverity()) && !exceptedVulnIds.contains(v.getVulnerabilityId()) && !"FIXED".equalsIgnoreCase(v.getStatus()) && !"FALSE_POSITIVE".equalsIgnoreCase(v.getStatus()))
                .count();
        long unexceptedMedium = vulnerabilities.stream()
                .filter(v -> "MEDIUM".equalsIgnoreCase(v.getSeverity()) && !exceptedVulnIds.contains(v.getVulnerabilityId()) && !"FIXED".equalsIgnoreCase(v.getStatus()) && !"FALSE_POSITIVE".equalsIgnoreCase(v.getStatus()))
                .count();

        int healthScore = Math.max(0, 100 - (int) (unexceptedCritical * 25 + unexceptedHigh * 15 + unexceptedMedium * 5));

        int sbomCount = sbomMetadataRepository.findFirstByOrderByGeneratedAtDesc()
                .map(SbomMetadataEntity::getComponentCount)
                .orElse(totalDeps);

        return SupplyChainSummaryDto.builder()
                .healthScore(healthScore)
                .totalDependencies(totalDeps)
                .mavenDependencies((int) mavenDeps)
                .npmDependencies((int) npmDeps)
                .totalVulnerabilities(totalVulns)
                .criticalCount((int) criticalCount)
                .highCount((int) highCount)
                .mediumCount((int) mediumCount)
                .lowCount((int) lowCount)
                .pendingTriageCount((int) pendingTriage)
                .activeExceptionsCount(activeExceptions.size())
                .sbomComponentsCount(sbomCount)
                .build();
    }

    @Override
    public List<DependencyItemDto> getDependencies(String ecosystem, String scope) {
        List<DependencyInventoryEntity> list;
        if (ecosystem != null && !ecosystem.isBlank() && scope != null && !scope.isBlank()) {
            list = dependencyInventoryRepository.findByEcosystemAndScope(ecosystem.toUpperCase(), scope.toLowerCase());
        } else if (ecosystem != null && !ecosystem.isBlank()) {
            list = dependencyInventoryRepository.findByEcosystem(ecosystem.toUpperCase());
        } else if (scope != null && !scope.isBlank()) {
            list = dependencyInventoryRepository.findByScope(scope.toLowerCase());
        } else {
            list = dependencyInventoryRepository.findAll();
        }

        return list.stream().map(this::toDependencyItemDto).collect(Collectors.toList());
    }

    @Override
    public List<VulnerabilityFindingDto> getVulnerabilities(String severity, String status) {
        List<DependencyVulnerabilityEntity> list;
        if (severity != null && !severity.isBlank() && status != null && !status.isBlank()) {
            list = dependencyVulnerabilityRepository.findBySeverityAndStatus(severity.toUpperCase(), status.toUpperCase());
        } else if (severity != null && !severity.isBlank()) {
            list = dependencyVulnerabilityRepository.findBySeverity(severity.toUpperCase());
        } else if (status != null && !status.isBlank()) {
            list = dependencyVulnerabilityRepository.findByStatus(status.toUpperCase());
        } else {
            list = dependencyVulnerabilityRepository.findAll();
        }

        Set<String> activeExceptionVulnIds = vulnerabilityExceptionRepository.findByIsActive(true)
                .stream().map(VulnerabilityExceptionEntity::getVulnerabilityId).collect(Collectors.toSet());

        return list.stream().map(v -> toVulnerabilityFindingDto(v, activeExceptionVulnIds)).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public VulnerabilityFindingDto triageVulnerability(TriageVulnerabilityRequest request, UserPrincipal actor, String ipAddress) {
        assertNotAuditor(actor, "triageVulnerability");

        if (request == null || request.getVulnerabilityId() == null || request.getVulnerabilityId().isBlank()) {
            throw new IllegalArgumentException("vulnerabilityId must not be blank");
        }
        if (request.getNewStatus() == null || request.getNewStatus().isBlank()) {
            throw new IllegalArgumentException("newStatus must not be blank");
        }

        DependencyVulnerabilityEntity vuln = dependencyVulnerabilityRepository.findByVulnerabilityId(request.getVulnerabilityId())
                .orElseThrow(() -> new ResourceNotFoundException("Vulnerability not found with ID: " + request.getVulnerabilityId()));

        String oldStatus = vuln.getStatus();
        vuln.setStatus(request.getNewStatus().toUpperCase());
        if (request.getReachabilityAssessment() != null && !request.getReachabilityAssessment().isBlank()) {
            vuln.setReachabilityAssessment(request.getReachabilityAssessment());
        }
        vuln.setUpdatedAt(Instant.now());
        dependencyVulnerabilityRepository.save(vuln);

        recordSupplyChainAudit(vuln.getComponentPurl(), "VULNERABILITY_TRIAGED",
                actor != null ? actor.getUsername() : "system",
                actor != null ? getPrimaryRole(actor) : "SYSTEM",
                ipAddress, "SUCCESS",
                "Triaged " + vuln.getVulnerabilityId() + " (" + vuln.getCveId() + ") from " + oldStatus + " to " + vuln.getStatus() + ". Reason: " + request.getReason());

        Set<String> activeExceptionVulnIds = vulnerabilityExceptionRepository.findByIsActive(true)
                .stream().map(VulnerabilityExceptionEntity::getVulnerabilityId).collect(Collectors.toSet());

        return toVulnerabilityFindingDto(vuln, activeExceptionVulnIds);
    }

    @Override
    @Transactional
    public VulnerabilityFindingDto registerException(CreateExceptionRequest request, UserPrincipal actor, String ipAddress) {
        assertNotAuditor(actor, "registerException");
        assertCanApproveException(actor);

        if (request == null || request.getVulnerabilityId() == null || request.getVulnerabilityId().isBlank()) {
            throw new IllegalArgumentException("vulnerabilityId must not be blank");
        }

        DependencyVulnerabilityEntity vuln = dependencyVulnerabilityRepository.findByVulnerabilityId(request.getVulnerabilityId())
                .orElseThrow(() -> new ResourceNotFoundException("Vulnerability not found with ID: " + request.getVulnerabilityId()));

        Instant now = Instant.now();
        int days = (request.getDurationDays() != null && request.getDurationDays() > 0) ? request.getDurationDays() : 60;
        Instant expiresAt = now.plus(days, ChronoUnit.DAYS);

        String exceptionId = "EXC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        VulnerabilityExceptionEntity exception = VulnerabilityExceptionEntity.builder()
                .exceptionId(exceptionId)
                .vulnerabilityId(vuln.getVulnerabilityId())
                .reason(request.getReason())
                .riskAssessment(request.getRiskAssessment())
                .mitigationDetails(request.getMitigationDetails())
                .ownerUsername(actor != null ? actor.getUsername() : "system")
                .approvedBy(actor != null ? actor.getUsername() : "admin")
                .isActive(true)
                .expiresAt(expiresAt)
                .createdAt(now)
                .build();
        vulnerabilityExceptionRepository.save(exception);

        // Update finding status to ACCEPTED_EXCEPTION
        vuln.setStatus("ACCEPTED_EXCEPTION");
        vuln.setUpdatedAt(now);
        dependencyVulnerabilityRepository.save(vuln);

        recordSupplyChainAudit(vuln.getComponentPurl(), "EXCEPTION_APPROVED",
                actor != null ? actor.getUsername() : "system",
                actor != null ? getPrimaryRole(actor) : "SYSTEM",
                ipAddress, "SUCCESS",
                "Approved exception " + exceptionId + " for " + vuln.getVulnerabilityId() + " until " + expiresAt + ". Reason: " + request.getReason());

        Set<String> activeExceptionVulnIds = vulnerabilityExceptionRepository.findByIsActive(true)
                .stream().map(VulnerabilityExceptionEntity::getVulnerabilityId).collect(Collectors.toSet());

        return toVulnerabilityFindingDto(vuln, activeExceptionVulnIds);
    }

    @Override
    public SbomSummaryDto getSbomSummary() {
        SbomMetadataEntity meta = sbomMetadataRepository.findFirstByOrderByGeneratedAtDesc()
                .orElseGet(() -> SbomMetadataEntity.builder()
                        .sbomId("SBOM-CURRENT")
                        .specVersion("1.6")
                        .format("CycloneDX")
                        .serialNumber("urn:uuid:" + UUID.randomUUID())
                        .componentCount((int) dependencyInventoryRepository.count())
                        .artifactSha256("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                        .generatedAt(Instant.now())
                        .build());

        List<DependencyInventoryEntity> allDeps = dependencyInventoryRepository.findAll();

        Map<String, Integer> licenseDist = new HashMap<>();
        Map<String, Integer> scopeDist = new HashMap<>();

        for (DependencyInventoryEntity dep : allDeps) {
            String lic = dep.getLicense() != null ? dep.getLicense() : "UNKNOWN";
            licenseDist.put(lic, licenseDist.getOrDefault(lic, 0) + 1);

            String scp = dep.getScope() != null ? dep.getScope() : "compile";
            scopeDist.put(scp, scopeDist.getOrDefault(scp, 0) + 1);
        }

        List<DependencyItemDto> samples = allDeps.stream().limit(10)
                .map(this::toDependencyItemDto)
                .collect(Collectors.toList());

        return SbomSummaryDto.builder()
                .sbomId(meta.getSbomId())
                .specVersion(meta.getSpecVersion())
                .format(meta.getFormat())
                .serialNumber(meta.getSerialNumber())
                .componentCount(meta.getComponentCount())
                .artifactSha256(meta.getArtifactSha256())
                .generatedAt(meta.getGeneratedAt())
                .licenseDistribution(licenseDist)
                .scopeDistribution(scopeDist)
                .sampleComponents(samples)
                .build();
    }

    @Override
    @Transactional
    public AutomatedScanResultDto runAutomatedScan(UserPrincipal actor, String ipAddress) {
        assertNotAuditor(actor, "runAutomatedScan");

        Instant now = Instant.now();
        String scanId = "SCAN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        List<DependencyInventoryEntity> dependencies = dependencyInventoryRepository.findAll();
        List<DependencyVulnerabilityEntity> vulnerabilities = dependencyVulnerabilityRepository.findAll();
        List<VulnerabilityExceptionEntity> activeExceptions = vulnerabilityExceptionRepository.findByIsActive(true);

        Set<String> activeExceptionVulnIds = activeExceptions.stream()
                .map(VulnerabilityExceptionEntity::getVulnerabilityId)
                .collect(Collectors.toSet());

        long criticalCount = 0;
        long highCount = 0;
        long mediumCount = 0;
        long lowCount = 0;

        List<VulnerabilityFindingDto> findingsDto = new ArrayList<>();
        for (DependencyVulnerabilityEntity v : vulnerabilities) {
            if ("FIXED".equalsIgnoreCase(v.getStatus()) || "FALSE_POSITIVE".equalsIgnoreCase(v.getStatus())) {
                continue;
            }
            boolean isExcepted = activeExceptionVulnIds.contains(v.getVulnerabilityId());
            if (!isExcepted) {
                if ("CRITICAL".equalsIgnoreCase(v.getSeverity())) criticalCount++;
                else if ("HIGH".equalsIgnoreCase(v.getSeverity())) highCount++;
                else if ("MEDIUM".equalsIgnoreCase(v.getSeverity())) mediumCount++;
                else if ("LOW".equalsIgnoreCase(v.getSeverity())) lowCount++;
            }
            findingsDto.add(toVulnerabilityFindingDto(v, activeExceptionVulnIds));
        }

        // CI/CD Security Gate: Fails if unexcepted CRITICAL > 0 or unexcepted HIGH > 0
        boolean isPassing = (criticalCount == 0 && highCount == 0);

        String message = isPassing
                ? "Supply-chain security scan PASSED. No blocking unmitigated critical or high vulnerabilities detected."
                : "Supply-chain security scan FAILED: " + criticalCount + " critical and " + highCount + " high unmitigated vulnerabilities detected.";

        recordSupplyChainAudit("ALL_COMPONENTS", "SCAN_EXECUTED",
                actor != null ? actor.getUsername() : "system",
                actor != null ? getPrimaryRole(actor) : "SYSTEM",
                ipAddress, isPassing ? "SUCCESS" : "WARNING",
                "Automated scan " + scanId + " evaluated " + dependencies.size() + " dependencies. Result: " + (isPassing ? "PASSED" : "FAILED"));

        return AutomatedScanResultDto.builder()
                .scanId(scanId)
                .isPassing(isPassing)
                .totalDependenciesScanned(dependencies.size())
                .vulnerabilitiesFound(findingsDto.size())
                .criticalCount((int) criticalCount)
                .highCount((int) highCount)
                .mediumCount((int) mediumCount)
                .lowCount((int) lowCount)
                .exceptionsApplied(activeExceptions.size())
                .scannedAt(now)
                .findings(findingsDto)
                .message(message)
                .build();
    }

    @Override
    public List<SupplyChainAuditDto> getAuditLedger() {
        return auditLedgerRepository.findTop50ByOrderByCreatedAtDesc().stream()
                .map(a -> SupplyChainAuditDto.builder()
                        .eventId(a.getEventId())
                        .componentPurl(a.getComponentPurl())
                        .action(a.getAction())
                        .actorUsername(a.getActorUsername())
                        .actorRole(a.getActorRole())
                        .ipAddress(a.getIpAddress())
                        .outcome(a.getOutcome())
                        .details(a.getDetails())
                        .payloadSha256(a.getPayloadSha256())
                        .createdAt(a.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void recordSupplyChainAudit(String componentPurl, String action, String actorUsername, String actorRole, String ipAddress, String outcome, String details) {
        String eventId = "EVT-SC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Instant now = Instant.now();
        String payloadToHash = eventId + ":" + (componentPurl != null ? componentPurl : "GLOBAL") + ":" + action + ":" + actorUsername + ":" + outcome + ":" + now.toEpochMilli();
        String sha256 = computeSha256(payloadToHash);

        SupplyChainAuditLedgerEntity ledger = SupplyChainAuditLedgerEntity.builder()
                .eventId(eventId)
                .componentPurl(componentPurl)
                .action(action)
                .actorUsername(actorUsername != null ? actorUsername : "system")
                .actorRole(actorRole != null ? actorRole : "SYSTEM")
                .ipAddress(ipAddress != null ? ipAddress : "127.0.0.1")
                .outcome(outcome != null ? outcome : "SUCCESS")
                .details(details)
                .payloadSha256(sha256)
                .createdAt(now)
                .build();
        auditLedgerRepository.save(ledger);
    }

    private String computeSha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            return "HASH_ERROR_" + System.currentTimeMillis();
        }
    }

    private DependencyItemDto toDependencyItemDto(DependencyInventoryEntity d) {
        return DependencyItemDto.builder()
                .id(d.getId())
                .componentPurl(d.getComponentPurl())
                .ecosystem(d.getEcosystem())
                .groupId(d.getGroupId())
                .artifactId(d.getArtifactId())
                .version(d.getVersion())
                .scope(d.getScope())
                .isDirect(d.getIsDirect())
                .license(d.getLicense())
                .sha256Checksum(d.getSha256Checksum())
                .createdAt(d.getCreatedAt())
                .build();
    }

    private VulnerabilityFindingDto toVulnerabilityFindingDto(DependencyVulnerabilityEntity v, Set<String> activeExceptions) {
        return VulnerabilityFindingDto.builder()
                .id(v.getId())
                .vulnerabilityId(v.getVulnerabilityId())
                .componentPurl(v.getComponentPurl())
                .cveId(v.getCveId())
                .severity(v.getSeverity())
                .cvssScore(v.getCvssScore())
                .summary(v.getSummary())
                .affectedVersions(v.getAffectedVersions())
                .fixedVersion(v.getFixedVersion())
                .status(v.getStatus())
                .reachabilityAssessment(v.getReachabilityAssessment())
                .remediationDeadline(v.getRemediationDeadline())
                .detectedAt(v.getDetectedAt())
                .isExceptionActive(activeExceptions.contains(v.getVulnerabilityId()))
                .build();
    }

    private void assertNotAuditor(UserPrincipal actor, String operation) {
        if (actor == null || actor.getAuthorities() == null) return;
        boolean hasAuditor = actor.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPPORT_AUDITOR") || a.getAuthority().equals("ROLE_SUPPORT_QUALITY_AUDITOR"));
        if (hasAuditor) {
            boolean hasAdmin = actor.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("ROLE_ADMIN"));
            if (!hasAdmin) {
                log.warn("Auditor Zero-Mutation Guard: Auditor [{}] denied operation [{}]", actor.getUsername(), operation);
                throw new AccessDeniedException("Auditor Zero-Mutation Guard: Read-only auditor role cannot perform supply chain mutations");
            }
        }
    }

    private void assertCanApproveException(UserPrincipal actor) {
        if (actor == null || actor.getAuthorities() == null) {
            throw new AccessDeniedException("Authentication required to approve vulnerability exceptions");
        }
        boolean hasAdmin = actor.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("ROLE_ADMIN"));
        if (!hasAdmin) {
            throw new AccessDeniedException("Administrative role required to approve vulnerability exceptions");
        }
    }

    private String getPrimaryRole(UserPrincipal actor) {
        if (actor == null || actor.getAuthorities() == null || actor.getAuthorities().isEmpty()) {
            return "ROLE_USER";
        }
        return actor.getAuthorities().iterator().next().getAuthority();
    }
}
