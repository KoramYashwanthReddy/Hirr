package com.hyrrapp.modules.support.architecture.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.architecture.dto.ArchitectureValidationReportDto;
import com.hyrrapp.modules.support.architecture.dto.BoundedContextDto;
import com.hyrrapp.modules.support.architecture.dto.CandidateServiceDto;
import com.hyrrapp.modules.support.architecture.dto.DataOwnershipItemDto;
import com.hyrrapp.modules.support.architecture.dto.DomainEventDefinitionDto;
import com.hyrrapp.modules.support.architecture.dto.SupportArchitectureOverviewDto;
import com.hyrrapp.modules.support.architecture.service.SupportArchitectureService;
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

@Service
@RequiredArgsConstructor
@Slf4j
public class SupportArchitectureServiceImpl implements SupportArchitectureService {

    private final ResourceLoader resourceLoader;
    private final ObjectMapper objectMapper;

    private SupportArchitectureOverviewDto cachedOverview;

    @PostConstruct
    public void init() {
        loadArchitectureCatalog();
    }

    private synchronized void loadArchitectureCatalog() {
        try {
            Resource res = resourceLoader.getResource("classpath:architecture/support-domain-decomposition.json");
            if (!res.exists()) {
                log.warn("Architecture artifact classpath:architecture/support-domain-decomposition.json not found");
                return;
            }
            try (InputStream is = res.getInputStream()) {
                JsonNode root = objectMapper.readTree(is);

                List<BoundedContextDto> contexts = new ArrayList<>();
                if (root.has("boundedContexts")) {
                    for (JsonNode n : root.get("boundedContexts")) {
                        contexts.add(objectMapper.treeToValue(n, BoundedContextDto.class));
                    }
                }

                List<CandidateServiceDto> services = new ArrayList<>();
                if (root.has("candidateServices")) {
                    for (JsonNode n : root.get("candidateServices")) {
                        services.add(objectMapper.treeToValue(n, CandidateServiceDto.class));
                    }
                }

                List<DomainEventDefinitionDto> events = new ArrayList<>();
                if (root.has("domainEvents")) {
                    for (JsonNode n : root.get("domainEvents")) {
                        events.add(objectMapper.treeToValue(n, DomainEventDefinitionDto.class));
                    }
                }

                List<DataOwnershipItemDto> ownership = new ArrayList<>();
                if (root.has("dataOwnership")) {
                    for (JsonNode n : root.get("dataOwnership")) {
                        ownership.add(objectMapper.treeToValue(n, DataOwnershipItemDto.class));
                    }
                }

                cachedOverview = SupportArchitectureOverviewDto.builder()
                        .system(root.path("system").asText("HirrApp Enterprise Support Platform"))
                        .phase(root.path("phase").asInt(1))
                        .module(root.path("module").asInt(3))
                        .roadmapTotalModules(root.path("roadmapTotalModules").asInt(120))
                        .roadmapTotalPhases(root.path("roadmapTotalPhases").asInt(24))
                        .version(root.path("version").asText("1.0.0"))
                        .totalBoundedContexts(contexts.size())
                        .totalCandidateServices(services.size())
                        .totalDomainEvents(events.size())
                        .totalDataOwnershipItems(ownership.size())
                        .boundedContexts(contexts)
                        .candidateServices(services)
                        .domainEvents(events)
                        .dataOwnership(ownership)
                        .build();

                cachedOverview.setValidationReport(runValidation(cachedOverview));
                log.info("Successfully loaded HirrApp Support Architecture catalog: {} contexts, {} candidate services, {} domain events",
                        contexts.size(), services.size(), events.size());
            }
        } catch (Exception e) {
            log.error("Failed to load architecture catalog artifact: {}", e.getMessage(), e);
        }
    }

    @Override
    public SupportArchitectureOverviewDto getArchitectureOverview() {
        if (cachedOverview == null) {
            loadArchitectureCatalog();
        }
        return cachedOverview;
    }

    @Override
    public List<BoundedContextDto> listBoundedContexts() {
        return getArchitectureOverview() != null ? getArchitectureOverview().getBoundedContexts() : List.of();
    }

    @Override
    public BoundedContextDto getBoundedContextById(String contextId) {
        return listBoundedContexts().stream()
                .filter(c -> c.getContextId().equalsIgnoreCase(contextId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Bounded context not found: " + contextId));
    }

    @Override
    public List<CandidateServiceDto> listCandidateServices() {
        return getArchitectureOverview() != null ? getArchitectureOverview().getCandidateServices() : List.of();
    }

    @Override
    public List<DomainEventDefinitionDto> listDomainEvents() {
        return getArchitectureOverview() != null ? getArchitectureOverview().getDomainEvents() : List.of();
    }

    @Override
    public List<DataOwnershipItemDto> listDataOwnership() {
        return getArchitectureOverview() != null ? getArchitectureOverview().getDataOwnership() : List.of();
    }

    @Override
    public ArchitectureValidationReportDto validateArchitecture() {
        return runValidation(getArchitectureOverview());
    }

    private ArchitectureValidationReportDto runValidation(SupportArchitectureOverviewDto overview) {
        if (overview == null) {
            return ArchitectureValidationReportDto.builder()
                    .valid(false)
                    .errors(List.of("Architecture overview is null or could not be loaded."))
                    .validationSummary("Validation failed: no architecture data loaded.")
                    .build();
        }

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        Set<String> contextIds = new HashSet<>();
        for (BoundedContextDto ctx : overview.getBoundedContexts()) {
            if (!contextIds.add(ctx.getContextId())) {
                errors.add("Duplicate Bounded Context ID detected: " + ctx.getContextId());
            }
            if (ctx.getRelevantRoadmapModules() != null) {
                for (Integer mod : ctx.getRelevantRoadmapModules()) {
                    if (mod < 1 || mod > 120) {
                        errors.add("Invalid roadmap module reference: " + mod + " in context " + ctx.getContextId());
                    }
                }
            }
        }

        Set<String> serviceIds = new HashSet<>();
        for (CandidateServiceDto svc : overview.getCandidateServices()) {
            if (!serviceIds.add(svc.getServiceId())) {
                errors.add("Duplicate Candidate Service ID detected: " + svc.getServiceId());
            }
            if (svc.getIncludedContexts() != null) {
                for (String cId : svc.getIncludedContexts()) {
                    if (!contextIds.contains(cId)) {
                        warnings.add("Service " + svc.getServiceId() + " references undefined context ID: " + cId);
                    }
                }
            }
        }

        Set<String> eventIds = new HashSet<>();
        for (DomainEventDefinitionDto evt : overview.getDomainEvents()) {
            if (!eventIds.add(evt.getEventId())) {
                errors.add("Duplicate Domain Event ID detected: " + evt.getEventId());
            }
            if (!contextIds.contains(evt.getProducerContext())) {
                warnings.add("Domain Event " + evt.getEventId() + " references unmanaged producer context: " + evt.getProducerContext());
            }
        }

        Set<String> ownedEntities = new HashSet<>();
        for (DataOwnershipItemDto item : overview.getDataOwnership()) {
            if (!ownedEntities.add(item.getEntity())) {
                errors.add("Duplicate authoritative data ownership detected for entity: " + item.getEntity());
            }
            if (!contextIds.contains(item.getOwningContext())) {
                warnings.add("Data entity " + item.getEntity() + " references unknown owning context: " + item.getOwningContext());
            }
        }

        boolean isValid = errors.isEmpty();
        String summary = isValid
                ? String.format("Architecture artifact valid: %d contexts, %d candidate services, %d domain events, %d data ownership records checked.",
                overview.getTotalBoundedContexts(), overview.getTotalCandidateServices(), overview.getTotalDomainEvents(), overview.getTotalDataOwnershipItems())
                : String.format("Architecture artifact has %d validation error(s) and %d warning(s).", errors.size(), warnings.size());

        return ArchitectureValidationReportDto.builder()
                .valid(isValid)
                .totalContextsChecked(overview.getTotalBoundedContexts())
                .totalServicesChecked(overview.getTotalCandidateServices())
                .totalEventsChecked(overview.getTotalDomainEvents())
                .totalOwnershipRecordsChecked(overview.getTotalDataOwnershipItems())
                .errors(errors)
                .warnings(warnings)
                .validationSummary(summary)
                .build();
    }
}

