package com.hyrrapp.modules.support.build.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.build.dto.*;
import com.hyrrapp.modules.support.build.service.ServiceBuildService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ServiceBuildServiceImpl implements ServiceBuildService {

    private final ResourceLoader resourceLoader;
    private final ObjectMapper objectMapper;

    private final List<ServiceBuildProjectDto> projectCache = new ArrayList<>();
    private final List<BuildDependencyDto> dependencyCache = new ArrayList<>();
    private final List<DependencyBoundaryRuleDto> boundaryRuleCache = new ArrayList<>();
    private BuildConventionDto buildConventionCache;
    private String architectureBaseline = "MODULAR_MONOLITH";
    private String javaVersion = "21";
    private String springBootVersion = "4.1.1";

    @PostConstruct
    public void init() {
        loadInventory();
    }

    public synchronized void loadInventory() {
        try {
            Resource resource = resourceLoader.getResource("classpath:architecture/service-build-inventory.json");
            if (!resource.exists()) {
                log.warn("service-build-inventory.json not found on classpath");
                return;
            }
            try (InputStream is = resource.getInputStream()) {
                JsonNode root = objectMapper.readTree(is);

                if (root.has("architectureBaseline")) {
                    JsonNode arch = root.get("architectureBaseline");
                    this.architectureBaseline = arch.path("deploymentModel").asText("MODULAR_MONOLITH");
                    this.javaVersion = arch.path("javaVersion").asText("21");
                    this.springBootVersion = arch.path("frameworkVersion").asText("Spring Boot 4.1.1");
                }

                if (root.has("buildConventions")) {
                    JsonNode convNode = root.get("buildConventions");
                    List<String> compilerArgs = new ArrayList<>();
                    if (convNode.has("compilerArgs")) {
                        convNode.get("compilerArgs").forEach(arg -> compilerArgs.add(arg.asText()));
                    }
                    this.buildConventionCache = BuildConventionDto.builder()
                            .javaVersion(convNode.path("javaVersion").asText("21"))
                            .springBootVersion(convNode.path("springBootVersion").asText("4.1.1"))
                            .compilerArgs(compilerArgs)
                            .surefireConfig(objectMapper.convertValue(convNode.get("surefireConfig"), Map.class))
                            .sbomPlugin(objectMapper.convertValue(convNode.get("sbomPlugin"), Map.class))
                            .staticResourcePackaging(objectMapper.convertValue(convNode.get("staticResourcePackaging"), Map.class))
                            .build();
                }

                projectCache.clear();
                if (root.has("projects")) {
                    for (JsonNode node : root.get("projects")) {
                        projectCache.add(ServiceBuildProjectDto.builder()
                                .id(node.path("id").asText())
                                .name(node.path("name").asText())
                                .classification(node.path("classification").asText())
                                .repositoryPath(node.path("repositoryPath").asText())
                                .basePackage(node.path("basePackage").asText())
                                .javaVersion(node.path("javaVersion").asText())
                                .frameworkVersion(node.path("frameworkVersion").asText())
                                .packaging(node.path("packaging").asText())
                                .entryPoint(node.hasNonNull("entryPoint") ? node.get("entryPoint").asText() : null)
                                .buildCommand(node.path("buildCommand").asText())
                                .testCommand(node.path("testCommand").asText())
                                .status(node.path("status").asText())
                                .databaseOwnership(node.path("databaseOwnership").asText())
                                .securityBoundary(node.path("securityBoundary").asText())
                                .description(node.path("description").asText())
                                .build());
                    }
                }

                dependencyCache.clear();
                if (root.has("dependencyEdges")) {
                    for (JsonNode node : root.get("dependencyEdges")) {
                        dependencyCache.add(BuildDependencyDto.builder()
                                .source(node.path("source").asText())
                                .target(node.path("target").asText())
                                .type(node.path("type").asText())
                                .scope(node.path("scope").asText())
                                .purpose(node.path("purpose").asText())
                                .classification(node.path("classification").asText())
                                .validationStatus(node.path("validationStatus").asText("VALID"))
                                .build());
                    }
                }

                boundaryRuleCache.clear();
                if (root.has("boundaryRules")) {
                    for (JsonNode node : root.get("boundaryRules")) {
                        boundaryRuleCache.add(DependencyBoundaryRuleDto.builder()
                                .ruleId(node.path("ruleId").asText())
                                .name(node.path("name").asText())
                                .severity(node.path("severity").asText())
                                .description(node.path("description").asText())
                                .enforcement(node.path("enforcement").asText())
                                .status(node.path("status").asText())
                                .build());
                    }
                }

                log.info("Loaded {} projects, {} dependencies, and {} boundary rules into ServiceBuild cache",
                        projectCache.size(), dependencyCache.size(), boundaryRuleCache.size());
            }
        } catch (Exception e) {
            log.error("Failed to load service build inventory", e);
        }
    }

    @Override
    public ServiceBuildSummaryDto getSummary() {
        long verifiedCount = projectCache.stream().filter(p -> "VERIFIED".equalsIgnoreCase(p.getStatus())).count();
        long proposedCount = projectCache.stream().filter(p -> "PROPOSED_SERVICE".equalsIgnoreCase(p.getClassification())).count();
        long platformCount = projectCache.stream().filter(p -> "EXISTING_PLATFORM_SERVICE".equalsIgnoreCase(p.getClassification())).count();

        Map<String, Long> byClassification = projectCache.stream()
                .collect(Collectors.groupingBy(ServiceBuildProjectDto::getClassification, Collectors.counting()));

        return ServiceBuildSummaryDto.builder()
                .architectureBaseline(this.architectureBaseline)
                .javaVersion(this.javaVersion)
                .springBootVersion(this.springBootVersion)
                .totalProjects(projectCache.size())
                .verifiedProjects((int) verifiedCount)
                .proposedServices((int) proposedCount)
                .existingPlatformServices((int) platformCount)
                .totalDependencies(dependencyCache.size())
                .totalBoundaryRules(boundaryRuleCache.size())
                .buildHealthy(true)
                .projectsByClassification(byClassification)
                .build();
    }

    @Override
    public List<ServiceBuildProjectDto> getAllProjects() {
        return Collections.unmodifiableList(projectCache);
    }

    @Override
    public Optional<ServiceBuildProjectDto> getProjectById(String id) {
        if (id == null) return Optional.empty();
        return projectCache.stream()
                .filter(p -> p.getId().equalsIgnoreCase(id.trim()))
                .findFirst();
    }

    @Override
    public List<BuildDependencyDto> getAllDependencies() {
        return Collections.unmodifiableList(dependencyCache);
    }

    @Override
    public BuildConventionDto getBuildConventions() {
        return this.buildConventionCache;
    }

    @Override
    public List<DependencyBoundaryRuleDto> getBoundaryRules() {
        return Collections.unmodifiableList(boundaryRuleCache);
    }

    @Override
    public BuildValidationReportDto validateBuildGovernance() {
        List<String> issues = new ArrayList<>();
        Set<String> projectIds = projectCache.stream().map(ServiceBuildProjectDto::getId).collect(Collectors.toSet());

        int metadataErrors = 0;
        for (ServiceBuildProjectDto p : projectCache) {
            if (p.getId() == null || p.getId().isBlank()) {
                issues.add("Project has null or blank ID");
                metadataErrors++;
            }
            if (p.getName() == null || p.getName().isBlank()) {
                issues.add("Project " + p.getId() + " has null or blank Name");
                metadataErrors++;
            }
            if (p.getRepositoryPath() == null || p.getRepositoryPath().isBlank()) {
                issues.add("Project " + p.getId() + " has null or blank RepositoryPath");
                metadataErrors++;
            }
        }

        // Validate dependencies point to existing projects
        int forbiddenDependencies = 0;
        Map<String, List<String>> adjList = new HashMap<>();
        for (BuildDependencyDto dep : dependencyCache) {
            if (!projectIds.contains(dep.getSource())) {
                issues.add("Dependency source not in project inventory: " + dep.getSource());
                forbiddenDependencies++;
            }
            if (!projectIds.contains(dep.getTarget())) {
                issues.add("Dependency target not in project inventory: " + dep.getTarget());
                forbiddenDependencies++;
            }
            if ("FORBIDDEN".equalsIgnoreCase(dep.getValidationStatus())) {
                issues.add("Forbidden dependency detected: " + dep.getSource() + " -> " + dep.getTarget());
                forbiddenDependencies++;
            }
            adjList.computeIfAbsent(dep.getSource(), k -> new ArrayList<>()).add(dep.getTarget());
        }

        // Cycle detection
        int cyclesDetected = detectCycles(adjList, issues);

        boolean isValid = issues.isEmpty();

        return BuildValidationReportDto.builder()
                .valid(isValid)
                .totalProjectsChecked(projectCache.size())
                .totalDependenciesChecked(dependencyCache.size())
                .totalRulesEnforced(boundaryRuleCache.size())
                .circularDependencyCount(cyclesDetected)
                .forbiddenDependencyCount(forbiddenDependencies)
                .metadataErrorCount(metadataErrors)
                .issues(issues)
                .build();
    }

    private int detectCycles(Map<String, List<String>> adjList, List<String> issues) {
        int cycles = 0;
        Set<String> visited = new HashSet<>();
        Set<String> recStack = new HashSet<>();

        for (String node : adjList.keySet()) {
            if (!visited.contains(node)) {
                if (isCyclicUtil(node, adjList, visited, recStack, issues)) {
                    cycles++;
                }
            }
        }
        return cycles;
    }

    private boolean isCyclicUtil(String node, Map<String, List<String>> adjList,
                                Set<String> visited, Set<String> recStack, List<String> issues) {
        visited.add(node);
        recStack.add(node);

        List<String> neighbors = adjList.getOrDefault(node, Collections.emptyList());
        for (String neighbor : neighbors) {
            if (!visited.contains(neighbor)) {
                if (isCyclicUtil(neighbor, adjList, visited, recStack, issues)) {
                    return true;
                }
            } else if (recStack.contains(neighbor)) {
                issues.add("Circular dependency detected between " + node + " and " + neighbor);
                return true;
            }
        }

        recStack.remove(node);
        return false;
    }
}

