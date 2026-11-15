package com.hyrrapp.modules.support.governance.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.governance.dto.ArchitectureDecisionRecordDto;
import com.hyrrapp.modules.support.governance.dto.ArchitectureGovernanceSummaryDto;
import com.hyrrapp.modules.support.governance.dto.GovernanceValidationReportDto;
import com.hyrrapp.modules.support.governance.dto.ModuleAcceptanceCriterionDto;
import com.hyrrapp.modules.support.governance.dto.NonFunctionalRequirementDto;
import com.hyrrapp.modules.support.governance.service.ArchitectureGovernanceService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ArchitectureGovernanceServiceImpl implements ArchitectureGovernanceService {

    private final ResourceLoader resourceLoader;
    private final ObjectMapper objectMapper;

    private ArchitectureGovernanceSummaryDto cachedSummary;

    @PostConstruct
    public void init() {
        loadRegistry();
    }

    private synchronized void loadRegistry() {
        try {
            Resource res = resourceLoader.getResource("classpath:architecture/architecture-governance-registry.json");
            if (!res.exists()) {
                log.warn("Governance registry classpath:architecture/architecture-governance-registry.json not found");
                return;
            }
            try (InputStream is = res.getInputStream()) {
                JsonNode root = objectMapper.readTree(is);

                List<ArchitectureDecisionRecordDto> adrs = new ArrayList<>();
                if (root.has("adrs")) {
                    for (JsonNode n : root.get("adrs")) {
                        adrs.add(objectMapper.treeToValue(n, ArchitectureDecisionRecordDto.class));
                    }
                }

                List<NonFunctionalRequirementDto> nfrs = new ArrayList<>();
                if (root.has("nfrs")) {
                    for (JsonNode n : root.get("nfrs")) {
                        nfrs.add(objectMapper.treeToValue(n, NonFunctionalRequirementDto.class));
                    }
                }

                List<ModuleAcceptanceCriterionDto> criteria = new ArrayList<>();
                if (root.has("moduleAcceptanceCriteria")) {
                    for (JsonNode n : root.get("moduleAcceptanceCriteria")) {
                        criteria.add(objectMapper.treeToValue(n, ModuleAcceptanceCriterionDto.class));
                    }
                }

                int accepted = (int) adrs.stream().filter(a -> "ACCEPTED".equalsIgnoreCase(a.getStatus())).count();
                int proposed = adrs.size() - accepted;
                int verifiedNfrs = (int) nfrs.stream().filter(n -> n.getVerificationStatus() != null && n.getVerificationStatus().contains("VERIFIED")).count();
                int passedModules = (int) criteria.stream().filter(c -> "PASS".equalsIgnoreCase(c.getAcceptanceStatus())).count();

                cachedSummary = ArchitectureGovernanceSummaryDto.builder()
                        .system(root.path("system").asText("HirrApp Enterprise Support Platform"))
                        .phase(root.path("phase").asInt(1))
                        .module(root.path("module").asInt(5))
                        .roadmapTotalModules(root.path("roadmapTotalModules").asInt(120))
                        .roadmapTotalPhases(root.path("roadmapTotalPhases").asInt(24))
                        .version(root.path("version").asText("1.0.0"))
                        .totalAdrs(adrs.size())
                        .acceptedAdrs(accepted)
                        .proposedAdrs(proposed)
                        .totalNfrs(nfrs.size())
                        .verifiedNfrs(verifiedNfrs)
                        .totalAcceptanceModules(criteria.size())
                        .passedModules(passedModules)
                        .adrs(adrs)
                        .nfrs(nfrs)
                        .moduleAcceptanceCriteria(criteria)
                        .build();

                cachedSummary.setValidationReport(runValidation(cachedSummary));
                log.info("Successfully loaded Architecture Governance Registry: {} ADRs ({} accepted), {} NFRs ({} verified), {} Module Acceptance records",
                        adrs.size(), accepted, nfrs.size(), verifiedNfrs, criteria.size());
            }
        } catch (Exception e) {
            log.error("Failed to load architecture governance registry artifact: {}", e.getMessage(), e);
        }
    }

    @Override
    public ArchitectureGovernanceSummaryDto getGovernanceSummary() {
        if (cachedSummary == null) {
            loadRegistry();
        }
        return cachedSummary;
    }

    @Override
    public List<ArchitectureDecisionRecordDto> listAdrs(String status, String category) {
        List<ArchitectureDecisionRecordDto> all = getGovernanceSummary() != null ? getGovernanceSummary().getAdrs() : List.of();
        return all.stream()
                .filter(a -> status == null || status.isBlank() || a.getStatus().equalsIgnoreCase(status))
                .filter(a -> category == null || category.isBlank() || a.getCategory().equalsIgnoreCase(category))
                .collect(Collectors.toList());
    }

    @Override
    public ArchitectureDecisionRecordDto getAdrById(String adrId) {
        return listAdrs(null, null).stream()
                .filter(a -> a.getAdrId().equalsIgnoreCase(adrId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("ADR not found: " + adrId));
    }

    @Override
    public List<NonFunctionalRequirementDto> listNfrs(String qualityAttribute, String priority, String status) {
        List<NonFunctionalRequirementDto> all = getGovernanceSummary() != null ? getGovernanceSummary().getNfrs() : List.of();
        return all.stream()
                .filter(n -> qualityAttribute == null || qualityAttribute.isBlank() || n.getQualityAttribute().equalsIgnoreCase(qualityAttribute))
                .filter(n -> priority == null || priority.isBlank() || n.getPriority().equalsIgnoreCase(priority))
                .filter(n -> status == null || status.isBlank() || n.getApprovalStatus().equalsIgnoreCase(status))
                .collect(Collectors.toList());
    }

    @Override
    public List<ModuleAcceptanceCriterionDto> listAcceptanceCriteria() {
        return getGovernanceSummary() != null ? getGovernanceSummary().getModuleAcceptanceCriteria() : List.of();
    }

    @Override
    public GovernanceValidationReportDto validateGovernance() {
        return runValidation(getGovernanceSummary());
    }

    private GovernanceValidationReportDto runValidation(ArchitectureGovernanceSummaryDto summary) {
        if (summary == null) {
            return GovernanceValidationReportDto.builder()
                    .valid(false)
                    .errors(List.of("Governance summary is null or uninitialized."))
                    .validationSummary("Validation failed: no governance registry loaded.")
                    .build();
        }

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        Set<String> adrIds = new HashSet<>();
        for (ArchitectureDecisionRecordDto adr : summary.getAdrs()) {
            if (!adrIds.add(adr.getAdrId())) {
                errors.add("Duplicate ADR ID detected: " + adr.getAdrId());
            }
            if (adr.getDecisionRationale() == null || adr.getDecisionRationale().isBlank()) {
                warnings.add("ADR " + adr.getAdrId() + " lacks decision rationale.");
            }
            if (adr.getRelatedRoadmapModules() != null) {
                for (Integer mod : adr.getRelatedRoadmapModules()) {
                    if (mod < 1 || mod > 120) {
                        errors.add("Invalid roadmap module reference: " + mod + " in ADR " + adr.getAdrId());
                    }
                }
            }
        }

        Set<String> nfrIds = new HashSet<>();
        for (NonFunctionalRequirementDto nfr : summary.getNfrs()) {
            if (!nfrIds.add(nfr.getNfrId())) {
                errors.add("Duplicate NFR ID detected: " + nfr.getNfrId());
            }
            if (nfr.getMeasurementMethod() == null || nfr.getMeasurementMethod().isBlank()) {
                errors.add("NFR " + nfr.getNfrId() + " lacks required measurement method.");
            }
            if (nfr.getTargetThreshold() == null || nfr.getTargetThreshold().isBlank()) {
                errors.add("NFR " + nfr.getNfrId() + " lacks target threshold.");
            }
        }

        Set<Integer> moduleNumbers = new HashSet<>();
        for (ModuleAcceptanceCriterionDto criterion : summary.getModuleAcceptanceCriteria()) {
            if (!moduleNumbers.add(criterion.getModuleNumber())) {
                errors.add("Duplicate Module Number in acceptance framework: " + criterion.getModuleNumber());
            }
            if (criterion.getModuleNumber() < 1 || criterion.getModuleNumber() > 120) {
                errors.add("Module Number outside roadmap bounds (1-120): " + criterion.getModuleNumber());
            }
        }

        boolean isValid = errors.isEmpty();
        String validationSummary = isValid
                ? String.format("Architecture governance registry valid: %d ADRs (%d accepted), %d NFRs (%d verified), %d module acceptance records verified.",
                summary.getTotalAdrs(), summary.getAcceptedAdrs(), summary.getTotalNfrs(), summary.getVerifiedNfrs(), summary.getTotalAcceptanceModules())
                : String.format("Architecture governance registry has %d error(s) and %d warning(s).", errors.size(), warnings.size());

        return GovernanceValidationReportDto.builder()
                .valid(isValid)
                .totalAdrsChecked(summary.getTotalAdrs())
                .totalNfrsChecked(summary.getTotalNfrs())
                .totalAcceptanceCriteriaChecked(summary.getTotalAcceptanceModules())
                .errors(errors)
                .warnings(warnings)
                .validationSummary(validationSummary)
                .build();
    }
}

