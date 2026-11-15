package com.hyrrapp.modules.support.matrix.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.matrix.dto.InteractionContractDto;
import com.hyrrapp.modules.support.matrix.dto.MasterServiceInventoryDto;
import com.hyrrapp.modules.support.matrix.dto.MatrixValidationReportDto;
import com.hyrrapp.modules.support.matrix.dto.ServiceDependencyDto;
import com.hyrrapp.modules.support.matrix.dto.ServiceResponsibilityDto;
import com.hyrrapp.modules.support.matrix.service.ServiceMatrixService;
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
public class ServiceMatrixServiceImpl implements ServiceMatrixService {

    private final ResourceLoader resourceLoader;
    private final ObjectMapper objectMapper;

    private MasterServiceInventoryDto cachedInventory;

    @PostConstruct
    public void init() {
        loadMatrix();
    }

    private synchronized void loadMatrix() {
        try {
            Resource res = resourceLoader.getResource("classpath:architecture/service-responsibility-matrix.json");
            if (!res.exists()) {
                log.warn("Matrix artifact classpath:architecture/service-responsibility-matrix.json not found");
                return;
            }
            try (InputStream is = res.getInputStream()) {
                JsonNode root = objectMapper.readTree(is);

                List<ServiceResponsibilityDto> services = new ArrayList<>();
                if (root.has("services")) {
                    for (JsonNode n : root.get("services")) {
                        services.add(objectMapper.treeToValue(n, ServiceResponsibilityDto.class));
                    }
                }

                List<ServiceDependencyDto> dependencies = new ArrayList<>();
                if (root.has("dependencies")) {
                    for (JsonNode n : root.get("dependencies")) {
                        dependencies.add(objectMapper.treeToValue(n, ServiceDependencyDto.class));
                    }
                }

                List<InteractionContractDto> contracts = new ArrayList<>();
                if (root.has("contracts")) {
                    for (JsonNode n : root.get("contracts")) {
                        contracts.add(objectMapper.treeToValue(n, InteractionContractDto.class));
                    }
                }

                int existing = (int) services.stream()
                        .filter(s -> "VERIFIED_EXISTING".equalsIgnoreCase(s.getImplementationStatus()))
                        .count();
                int proposed = services.size() - existing;

                cachedInventory = MasterServiceInventoryDto.builder()
                        .system(root.path("system").asText("HirrApp Enterprise Support Platform"))
                        .phase(root.path("phase").asInt(1))
                        .module(root.path("module").asInt(4))
                        .roadmapTotalModules(root.path("roadmapTotalModules").asInt(120))
                        .roadmapTotalPhases(root.path("roadmapTotalPhases").asInt(24))
                        .version(root.path("version").asText("1.0.0"))
                        .totalServices(services.size())
                        .existingVerifiedServices(existing)
                        .proposedServices(proposed)
                        .totalDependencies(dependencies.size())
                        .totalContracts(contracts.size())
                        .services(services)
                        .dependencies(dependencies)
                        .contracts(contracts)
                        .build();

                cachedInventory.setValidationReport(runValidation(cachedInventory));
                log.info("Successfully loaded HirrApp Service Responsibility Matrix: {} services ({} existing, {} proposed), {} dependencies, {} contracts",
                        services.size(), existing, proposed, dependencies.size(), contracts.size());
            }
        } catch (Exception e) {
            log.error("Failed to load service responsibility matrix artifact: {}", e.getMessage(), e);
        }
    }

    @Override
    public MasterServiceInventoryDto getMasterInventory() {
        if (cachedInventory == null) {
            loadMatrix();
        }
        return cachedInventory;
    }

    @Override
    public List<ServiceResponsibilityDto> listServices(String classification, String status) {
        List<ServiceResponsibilityDto> all = getMasterInventory() != null ? getMasterInventory().getServices() : List.of();
        return all.stream()
                .filter(s -> classification == null || classification.isBlank() || s.getImplementationClassification().equalsIgnoreCase(classification))
                .filter(s -> status == null || status.isBlank() || s.getImplementationStatus().equalsIgnoreCase(status))
                .collect(Collectors.toList());
    }

    @Override
    public ServiceResponsibilityDto getServiceById(String serviceId) {
        return listServices(null, null).stream()
                .filter(s -> s.getServiceId().equalsIgnoreCase(serviceId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Service not found: " + serviceId));
    }

    @Override
    public List<ServiceDependencyDto> listDependencies(String sourceService, String targetService) {
        List<ServiceDependencyDto> all = getMasterInventory() != null ? getMasterInventory().getDependencies() : List.of();
        return all.stream()
                .filter(d -> sourceService == null || sourceService.isBlank() || d.getSourceService().equalsIgnoreCase(sourceService))
                .filter(d -> targetService == null || targetService.isBlank() || d.getTargetService().equalsIgnoreCase(targetService))
                .collect(Collectors.toList());
    }

    @Override
    public List<InteractionContractDto> listContracts() {
        return getMasterInventory() != null ? getMasterInventory().getContracts() : List.of();
    }

    @Override
    public MatrixValidationReportDto validateMatrix() {
        return runValidation(getMasterInventory());
    }

    private MatrixValidationReportDto runValidation(MasterServiceInventoryDto inventory) {
        if (inventory == null) {
            return MatrixValidationReportDto.builder()
                    .valid(false)
                    .errors(List.of("Master inventory is null or uninitialized."))
                    .validationSummary("Validation failed: no matrix data available.")
                    .build();
        }

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        Set<String> serviceIds = new HashSet<>();
        for (ServiceResponsibilityDto svc : inventory.getServices()) {
            if (!serviceIds.add(svc.getServiceId())) {
                errors.add("Duplicate Service ID in matrix: " + svc.getServiceId());
            }
            if (svc.getPrimaryResponsibilities() == null || svc.getPrimaryResponsibilities().isEmpty()) {
                warnings.add("Service " + svc.getServiceId() + " has no primary responsibilities defined.");
            }
            if (svc.getExplicitExclusions() == null || svc.getExplicitExclusions().isEmpty()) {
                warnings.add("Service " + svc.getServiceId() + " lacks explicit architectural exclusions.");
            }
            if (svc.getRelatedRoadmapModules() != null) {
                for (Integer mod : svc.getRelatedRoadmapModules()) {
                    if (mod < 1 || mod > 120) {
                        errors.add("Invalid roadmap module reference: " + mod + " in service " + svc.getServiceId());
                    }
                }
            }
        }

        Set<String> depIds = new HashSet<>();
        for (ServiceDependencyDto dep : inventory.getDependencies()) {
            if (!depIds.add(dep.getDependencyId())) {
                errors.add("Duplicate Dependency ID: " + dep.getDependencyId());
            }
            if (!serviceIds.contains(dep.getSourceService())) {
                errors.add("Dependency " + dep.getDependencyId() + " has unknown source service: " + dep.getSourceService());
            }
            if (!serviceIds.contains(dep.getTargetService())) {
                errors.add("Dependency " + dep.getDependencyId() + " has unknown target service: " + dep.getTargetService());
            }
            if (dep.getSourceService().equalsIgnoreCase(dep.getTargetService())) {
                errors.add("Self-referential dependency detected on service: " + dep.getSourceService());
            }
        }

        // Check for synchronous circular dependencies
        for (ServiceDependencyDto d1 : inventory.getDependencies()) {
            if ("SYNCHRONOUS_API".equalsIgnoreCase(d1.getCommunicationStyle())) {
                for (ServiceDependencyDto d2 : inventory.getDependencies()) {
                    if ("SYNCHRONOUS_API".equalsIgnoreCase(d2.getCommunicationStyle())
                            && d1.getSourceService().equalsIgnoreCase(d2.getTargetService())
                            && d1.getTargetService().equalsIgnoreCase(d2.getSourceService())) {
                        errors.add("Circular synchronous dependency detected between " + d1.getSourceService() + " and " + d1.getTargetService());
                    }
                }
            }
        }

        Set<String> contractIds = new HashSet<>();
        for (InteractionContractDto ctr : inventory.getContracts()) {
            if (!contractIds.add(ctr.getContractId())) {
                errors.add("Duplicate Interaction Contract ID: " + ctr.getContractId());
            }
        }

        boolean isValid = errors.isEmpty();
        String summary = isValid
                ? String.format("Service responsibility matrix valid: %d services (%d existing, %d proposed), %d dependencies, %d interaction contracts verified.",
                inventory.getTotalServices(), inventory.getExistingVerifiedServices(), inventory.getProposedServices(),
                inventory.getTotalDependencies(), inventory.getTotalContracts())
                : String.format("Service responsibility matrix has %d error(s) and %d warning(s).", errors.size(), warnings.size());

        return MatrixValidationReportDto.builder()
                .valid(isValid)
                .totalServicesChecked(inventory.getTotalServices())
                .totalDependenciesChecked(inventory.getTotalDependencies())
                .totalContractsChecked(inventory.getTotalContracts())
                .errors(errors)
                .warnings(warnings)
                .validationSummary(summary)
                .build();
    }
}

