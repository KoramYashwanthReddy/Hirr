package com.hyrrapp.jobs.form.store;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.jobs.form.document.JobForm;
import com.hyrrapp.jobs.model.JobPosting;
import com.hyrrapp.jobs.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/** Job-scoped form store in job_postings.form_schema. Company templates route to core. */
@Component
@RequiredArgsConstructor
public class FormJsonStore {
    private final JobPostingRepository jobs;
    private final ObjectMapper mapper;

    public Optional<JobForm> findById(Long id) {
        return allForms().stream().filter(form -> id.equals(form.getId())).findFirst();
    }

    public Optional<JobForm> findByIdAndCompanyId(Long id, Long companyId) {
        return findById(id).filter(form -> companyId.equals(form.getCompanyId()));
    }

    public Optional<JobForm> findByJobId(Long jobId) {
        return findAllByJobId(jobId).stream().findFirst();
    }

    public Optional<JobForm> findByCompanyIdAndJobId(Long companyId, Long jobId) {
        return findAllByJobId(jobId).stream().filter(form -> companyId.equals(form.getCompanyId())).findFirst();
    }

    public List<JobForm> findAllByJobId(Long jobId) {
        return jobs.findById(jobId).map(job -> readForms(job)).orElse(List.of());
    }

    public List<JobForm> findByCompanyId(Long companyId) {
        return allForms().stream().filter(form -> companyId.equals(form.getCompanyId())).toList();
    }

    public List<JobForm> findByIsTemplateTrue() { return List.of(); }
    public List<JobForm> findAvailableTemplates(Long companyId) { return List.of(); }

    public List<JobForm> allForms() {
        List<JobForm> result = new ArrayList<>();
        for (int page = 0; ; page++) {
            var batch = jobs.findAll(PageRequest.of(page, 200));
            batch.forEach(job -> result.addAll(readForms(job)));
            if (!batch.hasNext()) break;
        }
        return result;
    }

    @Transactional
    public JobForm save(JobForm form) {
        if (form.getJobId() == null || form.getCompanyId() == null) {
            throw new IllegalArgumentException("Company templates must be written by the core company service");
        }
        JobPosting job = jobs.findById(form.getJobId())
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting", "id", form.getJobId()));
        if (!form.getCompanyId().equals(job.getCompanyId())) throw new ResourceNotFoundException("JobPosting", "id", form.getJobId());
        if (form.getId() == null) form.setId(ThreadLocalRandom.current().nextLong(1, 1L << 53));
        LocalDateTime now = LocalDateTime.now();
        if (form.getCreatedAt() == null) form.setCreatedAt(now);
        form.setUpdatedAt(now);
        ObjectNode root = objectRoot(job.getFormSchema());
        ArrayNode forms = root.withArray("forms");
        ObjectNode replacement = mapper.valueToTree(form);
        replacement.put("createdAt", form.getCreatedAt().toString());
        replacement.put("updatedAt", form.getUpdatedAt().toString());
        boolean updated = false;
        for (int index = 0; index < forms.size(); index++) {
            if (forms.get(index).path("id").asLong() == form.getId()) {
                replacement.set("versions", forms.get(index).path("versions").deepCopy());
                forms.set(index, replacement);
                updated = true;
                break;
            }
        }
        if (!updated) { replacement.putArray("versions"); forms.add(replacement); }
        job.setFormSchema(root);
        if (job.getDynamicFormId() == null) job.setDynamicFormId(form.getId());
        jobs.save(job);
        return form;
    }

    @Transactional
    public void mutate(Long formId, Consumer<ObjectNode> mutation) {
        JobForm form = findById(formId).orElseThrow(() -> new ResourceNotFoundException("Form", "id", formId));
        JobPosting job = jobs.findById(form.getJobId()).orElseThrow();
        ObjectNode root = objectRoot(job.getFormSchema());
        for (JsonNode node : root.withArray("forms")) if (node.path("id").asLong() == formId) {
            mutation.accept((ObjectNode) node);
            job.setFormSchema(root);
            jobs.save(job);
            return;
        }
        throw new ResourceNotFoundException("Form", "id", formId);
    }

    public List<JsonNode> versionNodes(Long formId) {
        JobForm form = findById(formId).orElseThrow(() -> new ResourceNotFoundException("Form", "id", formId));
        JsonNode root = jobs.findById(form.getJobId()).orElseThrow().getFormSchema();
        for (JsonNode node : root.path("forms")) if (node.path("id").asLong() == formId) {
            List<JsonNode> result = new ArrayList<>();
            node.path("versions").forEach(result::add);
            return result;
        }
        return List.of();
    }

    private ObjectNode objectRoot(JsonNode value) {
        return value != null && value.isObject() ? (ObjectNode) value.deepCopy() : mapper.createObjectNode();
    }

    private List<JobForm> readForms(JobPosting job) {
        List<JobForm> result = new ArrayList<>();
        JsonNode root = job.getFormSchema();
        if (root == null || !root.path("forms").isArray()) return result;
        for (JsonNode item : root.path("forms")) {
            JobForm form = JobForm.builder()
                    .id(item.path("id").asLong()).companyId(job.getCompanyId()).jobId(job.getId())
                    .name(item.path("name").asText(null)).description(item.path("description").asText(null))
                    .isTemplate(item.path("isTemplate").asBoolean(false))
                    .templateCategory(item.path("templateCategory").asText(null))
                    .currentDraftVersion(item.path("currentDraftVersion").asInt(1))
                    .publishedVersion(item.path("publishedVersion").isNumber() ? item.path("publishedVersion").asInt() : null)
                    .createdBy(item.path("createdBy").asText(null)).build();
            if (item.hasNonNull("createdAt")) form.setCreatedAt(LocalDateTime.parse(item.path("createdAt").asText()));
            if (item.hasNonNull("updatedAt")) form.setUpdatedAt(LocalDateTime.parse(item.path("updatedAt").asText()));
            result.add(form);
        }
        return result;
    }
}
