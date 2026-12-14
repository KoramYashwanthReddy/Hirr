package com.hyrrapp.modules.hiringmanager.store;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.hiringmanager.document.WorkflowTemplateSnapshot;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Reusable requisition workflows under companies.hiring_templates.requisitionWorkflowTemplates. */
@Component @RequiredArgsConstructor
public class WorkflowTemplateJsonStore {
    private static final String KEY = "requisitionWorkflowTemplates";
    private final CompanyRepository companies;
    private final ObjectMapper mapper;

    public List<WorkflowTemplateSnapshot> findByCompanyId(Long companyId) {
        return companies.findById(companyId).map(this::read).orElse(List.of());
    }

    public Optional<WorkflowTemplateSnapshot> findById(Long id) {
        for (int page = 0; ; page++) {
            var batch = companies.findAll(PageRequest.of(page, 200));
            for (Company company : batch) {
                Optional<WorkflowTemplateSnapshot> found = read(company).stream().filter(t -> id.equals(t.getId())).findFirst();
                if (found.isPresent()) return found;
            }
            if (!batch.hasNext()) return Optional.empty();
        }
    }

    public Optional<WorkflowTemplateSnapshot> findByCompanyIdAndDepartmentIgnoreCase(Long companyId, String department) {
        if (department == null) return Optional.empty();
        return findByCompanyId(companyId).stream().filter(t -> department.equalsIgnoreCase(t.getDepartment())).findFirst();
    }

    public Optional<WorkflowTemplateSnapshot> findByCompanyIdAndIsDefaultTrue(Long companyId) {
        return findByCompanyId(companyId).stream().filter(t -> Boolean.TRUE.equals(t.getIsDefault())).findFirst();
    }

    @Transactional
    public WorkflowTemplateSnapshot save(WorkflowTemplateSnapshot template) {
        Company company = companies.findByIdForUpdate(template.getCompanyId())
                .orElseThrow(() -> new ResourceNotFoundException("Company", "id", template.getCompanyId()));
        if (template.getId() == null) template.setId(ThreadLocalRandom.current().nextLong(1, 1L << 53));
        LocalDateTime now = LocalDateTime.now();
        if (template.getCreatedAt() == null) template.setCreatedAt(now);
        template.setUpdatedAt(now);
        ObjectNode root = objectRoot(company);
        ArrayNode entries = entries(root);
        ObjectNode replacement = mapper.valueToTree(template);
        replacement.put("createdAt", template.getCreatedAt().toString());
        replacement.put("updatedAt", template.getUpdatedAt().toString());
        boolean updated = false;
        for (int i = 0; i < entries.size(); i++) if (entries.get(i).path("id").asLong() == template.getId()) {
            entries.set(i, replacement);
            updated = true;
            break;
        }
        if (!updated) entries.add(replacement);
        root.set(KEY, entries);
        root.remove("requisitionWorkflows");
        company.setHiringTemplates(mapper.convertValue(root, Map.class));
        companies.save(company);
        return template;
    }

    private List<WorkflowTemplateSnapshot> read(Company company) {
        List<WorkflowTemplateSnapshot> result = new ArrayList<>();
        for (JsonNode value : entries(objectRoot(company))) {
            ObjectNode node = (ObjectNode) value.deepCopy();
            alias(node, "company_id", "companyId");
            alias(node, "is_default", "isDefault");
            alias(node, "created_at", "createdAt");
            alias(node, "updated_at", "updatedAt");
            if (!node.has("stagesJson") && node.has("stages")) node.put("stagesJson", node.path("stages").toString());
            node.remove("stages");
            node.put("companyId", company.getId());
            try { result.add(mapper.treeToValue(node, WorkflowTemplateSnapshot.class)); }
            catch (Exception ex) { throw new IllegalStateException("Invalid requisition templates for company " + company.getId(), ex); }
        }
        return result;
    }

    private ArrayNode entries(ObjectNode root) {
        JsonNode node = root.has(KEY) ? root.path(KEY) : root.path("requisitionWorkflows");
        return node.isArray() ? (ArrayNode) node.deepCopy() : mapper.createArrayNode();
    }

    private ObjectNode objectRoot(Company company) {
        JsonNode node = mapper.valueToTree(company.getHiringTemplates());
        return node.isObject() ? (ObjectNode) node.deepCopy() : mapper.createObjectNode();
    }

    private void alias(ObjectNode node, String oldName, String newName) {
        if (!node.has(newName) && node.has(oldName)) node.set(newName, node.get(oldName));
        node.remove(oldName);
    }
}
