package com.hyrrapp.modules.jobs.form.store;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.jobs.form.document.FormSnapshot;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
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

/** JSONB-backed form store. No form or version table is read or written. */
@Component
@RequiredArgsConstructor
public class FormJsonStore {
    private final JobPostingRepository jobs;
    private final CompanyRepository companies;
    private final ObjectMapper mapper;

    public Optional<FormSnapshot> findById(Long id) {
        return allForms().stream().filter(form -> id.equals(form.getId())).findFirst();
    }

    public Optional<FormSnapshot> findByIdAndCompanyId(Long id, Long companyId) {
        return findById(id).filter(form -> companyId.equals(form.getCompanyId()));
    }

    public Optional<FormSnapshot> findByJobId(Long jobId) {
        return findAllByJobId(jobId).stream().findFirst();
    }

    public Optional<FormSnapshot> findByCompanyIdAndJobId(Long companyId, Long jobId) {
        return findAllByJobId(jobId).stream().filter(form -> companyId.equals(form.getCompanyId())).findFirst();
    }

    public List<FormSnapshot> findAllByJobId(Long jobId) {
        return jobs.findById(jobId).map(job -> readForms(job.getFormSchema(), job.getCompanyId(), jobId)).orElse(List.of());
    }

    public List<FormSnapshot> findByCompanyIdAndJobIdIsNull(Long companyId) {
        return companies.findById(companyId)
                .map(company -> readForms(mapper.valueToTree(company.getHiringTemplates()), companyId, null))
                .orElse(List.of());
    }

    public List<FormSnapshot> findByCompanyId(Long companyId) {
        return allForms().stream().filter(form -> companyId.equals(form.getCompanyId())).toList();
    }

    public List<FormSnapshot> findByIsTemplateTrue() {
        return allForms().stream().filter(form -> Boolean.TRUE.equals(form.getIsTemplate())).toList();
    }

    public List<FormSnapshot> findAvailableTemplates(Long companyId) {
        return findByCompanyIdAndJobIdIsNull(companyId).stream()
                .filter(form -> Boolean.TRUE.equals(form.getIsTemplate())).toList();
    }

    public List<FormSnapshot> allForms() {
        List<FormSnapshot> result = new ArrayList<>();
        for (int page = 0; ; page++) {
            var batch = jobs.findAll(PageRequest.of(page, 200));
            batch.forEach(job -> result.addAll(readForms(job.getFormSchema(), job.getCompanyId(), job.getId())));
            if (!batch.hasNext()) break;
        }
        for (int page = 0; ; page++) {
            var batch = companies.findAll(PageRequest.of(page, 200));
            batch.forEach(company -> result.addAll(readForms(
                    mapper.valueToTree(company.getHiringTemplates()), company.getId(), null)));
            if (!batch.hasNext()) break;
        }
        return result;
    }

    @Transactional
    public FormSnapshot save(FormSnapshot form) {
        if (form.getCompanyId() == null) throw new IllegalArgumentException("Form company is required");
        if (form.getId() == null) form.setId(ThreadLocalRandom.current().nextLong(1, 1L << 53));
        LocalDateTime now = LocalDateTime.now();
        if (form.getCreatedAt() == null) form.setCreatedAt(now);
        form.setUpdatedAt(now);
        if (form.getJobId() != null) {
            JobPosting job = jobs.findByIdForUpdate(form.getJobId())
                    .orElseThrow(() -> new ResourceNotFoundException("JobPosting", "id", form.getJobId()));
            if (!form.getCompanyId().equals(job.getCompanyId())) throw new ResourceNotFoundException("JobPosting", "id", form.getJobId());
            ObjectNode root = objectRoot(job.getFormSchema());
            upsert(root.withArray("forms"), form);
            job.setFormSchema(root);
            if (job.getDynamicFormId() == null) job.setDynamicFormId(form.getId());
            jobs.save(job);
        } else {
            Company company = companies.findByIdForUpdate(form.getCompanyId())
                    .orElseThrow(() -> new ResourceNotFoundException("Company", "id", form.getCompanyId()));
            ObjectNode root = objectRoot(mapper.valueToTree(company.getHiringTemplates()));
            upsert(root.withArray("forms"), form);
            company.setHiringTemplates(mapper.convertValue(root, java.util.Map.class));
            companies.save(company);
        }
        return form;
    }

    @Transactional
    public void mutate(Long formId, Consumer<ObjectNode> mutation) {
        FormSnapshot form = findById(formId).orElseThrow(() -> new ResourceNotFoundException("Form", "id", formId));
        if (form.getJobId() != null) {
            JobPosting job = jobs.findByIdForUpdate(form.getJobId()).orElseThrow();
            ObjectNode root = objectRoot(job.getFormSchema());
            mutation.accept(findNode(root.withArray("forms"), formId));
            job.setFormSchema(root);
            jobs.save(job);
        } else {
            Company company = companies.findByIdForUpdate(form.getCompanyId()).orElseThrow();
            ObjectNode root = objectRoot(mapper.valueToTree(company.getHiringTemplates()));
            mutation.accept(findNode(root.withArray("forms"), formId));
            company.setHiringTemplates(mapper.convertValue(root, java.util.Map.class));
            companies.save(company);
        }
    }

    public List<JsonNode> versionNodes(Long formId) {
        FormSnapshot form = findById(formId).orElseThrow(() -> new ResourceNotFoundException("Form", "id", formId));
        JsonNode root = form.getJobId() != null
                ? jobs.findById(form.getJobId()).orElseThrow().getFormSchema()
                : mapper.valueToTree(companies.findById(form.getCompanyId()).orElseThrow().getHiringTemplates());
        for (JsonNode node : root.path("forms")) if (node.path("id").asLong() == formId) {
            List<JsonNode> versions = new ArrayList<>();
            node.path("versions").forEach(versions::add);
            return versions;
        }
        return List.of();
    }

    private void upsert(ArrayNode forms, FormSnapshot form) {
        ObjectNode replacement = mapper.valueToTree(form);
        replacement.put("createdAt", form.getCreatedAt().toString());
        replacement.put("updatedAt", form.getUpdatedAt().toString());
        for (int index = 0; index < forms.size(); index++) {
            if (forms.get(index).path("id").asLong() == form.getId()) {
                replacement.set("versions", forms.get(index).path("versions").deepCopy());
                forms.set(index, replacement);
                return;
            }
        }
        replacement.putArray("versions");
        forms.add(replacement);
    }

    private ObjectNode findNode(ArrayNode forms, Long id) {
        for (JsonNode node : forms) if (node.path("id").asLong() == id) return (ObjectNode) node;
        throw new ResourceNotFoundException("Form", "id", id);
    }

    private ObjectNode objectRoot(JsonNode value) {
        return value != null && value.isObject() ? (ObjectNode) value.deepCopy() : mapper.createObjectNode();
    }

    private List<FormSnapshot> readForms(JsonNode root, Long companyId, Long jobId) {
        List<FormSnapshot> result = new ArrayList<>();
        if (root == null) return result;
        JsonNode entries = jobId == null ? root.path("forms") : root.path("forms");
        if (!entries.isArray()) return result;
        for (JsonNode item : entries) {
            FormSnapshot form = FormSnapshot.builder()
                    .id(item.path("id").asLong())
                    .companyId(companyId).jobId(jobId)
                    .name(item.path("name").asText(null))
                    .description(item.path("description").asText(null))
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
