package com.hyrrapp.modules.recruitment.store;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.recruitment.document.ScreeningCriteriaSnapshot;
import com.hyrrapp.modules.recruitment.document.ScreeningCriterionSnapshot;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Screening definitions and immutable historical versions in job_postings.screening_config. */
@Component @RequiredArgsConstructor
public class ScreeningCriteriaJsonStore {
    private final JobPostingRepository jobs;
    private final ObjectMapper mapper;

    public Optional<ScreeningCriteriaSnapshot> findByJobIdAndIsActiveTrue(Long jobId) {
        return findByJobIdOrderByVersionDesc(jobId).stream().filter(c -> Boolean.TRUE.equals(c.getIsActive())).findFirst();
    }

    public Optional<ScreeningCriteriaSnapshot> findByJobIdAndVersion(Long jobId, Integer version) {
        return findByJobIdOrderByVersionDesc(jobId).stream().filter(c -> version.equals(c.getVersion())).findFirst();
    }

    public Optional<ScreeningCriteriaSnapshot> findTopByJobIdOrderByVersionDesc(Long jobId) {
        return findByJobIdOrderByVersionDesc(jobId).stream().findFirst();
    }

    public List<ScreeningCriteriaSnapshot> findByJobIdOrderByVersionDesc(Long jobId) {
        return jobs.findById(jobId).map(this::read).orElse(List.of()).stream()
                .sorted(Comparator.comparing(ScreeningCriteriaSnapshot::getVersion).reversed()).toList();
    }

    public List<ScreeningCriteriaSnapshot> findByCompanyId(Long companyId) {
        List<ScreeningCriteriaSnapshot> result = new ArrayList<>();
        for (int page = 0; ; page++) {
            var batch = jobs.findAll(PageRequest.of(page, 200));
            batch.stream().filter(job -> companyId.equals(job.getCompanyId())).forEach(job -> result.addAll(read(job)));
            if (!batch.hasNext()) return result;
        }
    }

    @Transactional
    public ScreeningCriteriaSnapshot save(ScreeningCriteriaSnapshot criteria) {
        JobPosting job = jobs.findById(criteria.getJobId())
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting", "id", criteria.getJobId()));
        if (!Objects.equals(job.getCompanyId(), criteria.getCompanyId())) {
            throw new ResourceNotFoundException("JobPosting", "id", criteria.getJobId());
        }
        if (criteria.getId() == null) criteria.setId(newId());
        LocalDateTime now = LocalDateTime.now();
        if (criteria.getCreatedAt() == null) criteria.setCreatedAt(now);
        criteria.setUpdatedAt(now);
        if (criteria.getItems() != null) for (ScreeningCriterionSnapshot item : criteria.getItems()) {
            if (item.getId() == null) item.setId(newId());
        }
        ObjectNode root = objectRoot(job.getScreeningConfig());
        ArrayNode entries = root.withArray("criteria");
        ObjectNode replacement = mapper.valueToTree(criteria);
        replacement.put("createdAt", criteria.getCreatedAt().toString());
        replacement.put("updatedAt", criteria.getUpdatedAt().toString());
        boolean updated = false;
        for (int i = 0; i < entries.size(); i++) if (entries.get(i).path("id").asLong() == criteria.getId()) {
            entries.set(i, replacement);
            updated = true;
            break;
        }
        if (!updated) entries.add(replacement);
        job.setScreeningConfig(root);
        jobs.save(job);
        return criteria;
    }

    private List<ScreeningCriteriaSnapshot> read(JobPosting job) {
        List<ScreeningCriteriaSnapshot> result = new ArrayList<>();
        JsonNode root = job.getScreeningConfig();
        if (root == null || !root.path("criteria").isArray()) return result;
        for (JsonNode node : root.path("criteria")) {
            ObjectNode normalized = (ObjectNode) node.deepCopy();
            ArrayNode items = mapper.createArrayNode();
            for (JsonNode item : node.path("items")) {
                ObjectNode copy = (ObjectNode) item.deepCopy();
                alias(copy, "criteria_id", "criteriaId");
                alias(copy, "evaluation_instructions", "evaluationInstructions");
                alias(copy, "is_required", "isRequired");
                alias(copy, "min_score", "minScore");
                alias(copy, "max_score", "maxScore");
                alias(copy, "rule_type", "ruleType");
                alias(copy, "display_order", "displayOrder");
                copy.remove("criteriaId");
                items.add(copy);
            }
            normalized.set("items", items);
            normalized.put("jobId", job.getId());
            normalized.put("companyId", job.getCompanyId());
            try { result.add(mapper.treeToValue(normalized, ScreeningCriteriaSnapshot.class)); }
            catch (Exception ex) { throw new IllegalStateException("Invalid screening configuration for job " + job.getId(), ex); }
        }
        return result;
    }

    private void alias(ObjectNode node, String oldName, String newName) {
        if (!node.has(newName) && node.has(oldName)) node.set(newName, node.get(oldName));
        node.remove(oldName);
    }

    private ObjectNode objectRoot(JsonNode node) {
        return node != null && node.isObject() ? (ObjectNode) node.deepCopy() : mapper.createObjectNode();
    }

    private long newId() { return ThreadLocalRandom.current().nextLong(1, 1L << 53); }
}
