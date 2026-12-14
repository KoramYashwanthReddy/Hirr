package com.hyrrapp.modules.hiringmanager.store;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.hiringmanager.document.ApprovalStageSnapshot;
import com.hyrrapp.modules.hiringmanager.entity.JobRequisition;
import com.hyrrapp.modules.hiringmanager.repository.JobRequisitionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Requisition stage state in job_requisitions.approval_chain. */
@Component @RequiredArgsConstructor
public class ApprovalChainJsonStore {
    private final JobRequisitionRepository requisitions;
    private final ObjectMapper mapper;

    public List<ApprovalStageSnapshot> findByRequisitionIdOrderByStageOrderAsc(Long requisitionId) {
        return requisitions.findById(requisitionId).map(this::read).orElse(List.of()).stream()
                .sorted(Comparator.comparing(ApprovalStageSnapshot::getStageOrder)).toList();
    }

    public Optional<ApprovalStageSnapshot> findByRequisitionIdAndStageOrder(Long requisitionId, Integer order) {
        return findByRequisitionIdOrderByStageOrderAsc(requisitionId).stream()
                .filter(stage -> order.equals(stage.getStageOrder())).findFirst();
    }

    @Transactional
    public void deleteByRequisitionId(Long requisitionId) {
        JobRequisition req = requisitions.findById(requisitionId).orElseThrow();
        ObjectNode root = objectRoot(req.getApprovalChain());
        root.set("stages", mapper.createArrayNode());
        req.setApprovalChain(root);
        requisitions.save(req);
    }

    @Transactional
    public ApprovalStageSnapshot save(ApprovalStageSnapshot stage) {
        JobRequisition req = requisitions.findById(stage.getRequisitionId())
                .orElseThrow(() -> new ResourceNotFoundException("JobRequisition", "id", stage.getRequisitionId()));
        if (!Objects.equals(req.getCompanyId(), stage.getCompanyId())) {
            throw new ResourceNotFoundException("JobRequisition", "id", stage.getRequisitionId());
        }
        if (stage.getId() == null) stage.setId(ThreadLocalRandom.current().nextLong(1, 1L << 53));
        LocalDateTime now = LocalDateTime.now();
        if (stage.getCreatedAt() == null) stage.setCreatedAt(now);
        stage.setUpdatedAt(now);
        ObjectNode root = objectRoot(req.getApprovalChain());
        ArrayNode entries = root.withArray("stages");
        ObjectNode replacement = mapper.valueToTree(stage);
        replacement.put("createdAt", stage.getCreatedAt().toString());
        replacement.put("updatedAt", stage.getUpdatedAt().toString());
        if (stage.getDeadline() != null) replacement.put("deadline", stage.getDeadline().toString());
        if (stage.getDecidedAt() != null) replacement.put("decidedAt", stage.getDecidedAt().toString());
        boolean updated = false;
        for (int i = 0; i < entries.size(); i++) if (entries.get(i).path("id").asLong() == stage.getId()
                || entries.get(i).path("stageOrder").asInt(-1) == stage.getStageOrder()) {
            entries.set(i, replacement);
            updated = true;
            break;
        }
        if (!updated) entries.add(replacement);
        req.setApprovalChain(root);
        requisitions.save(req);
        return stage;
    }

    private List<ApprovalStageSnapshot> read(JobRequisition req) {
        JsonNode root = req.getApprovalChain();
        if (root == null || !root.path("stages").isArray()) return List.of();
        List<ApprovalStageSnapshot> result = new ArrayList<>();
        for (JsonNode value : root.path("stages")) {
            ObjectNode node = (ObjectNode) value.deepCopy();
            alias(node, "requisition_id", "requisitionId");
            alias(node, "company_id", "companyId");
            alias(node, "stage_order", "stageOrder");
            alias(node, "stage_name", "stageName");
            alias(node, "approver_role", "approverRole");
            alias(node, "approver_user_id", "approverUserId");
            alias(node, "approver_email", "approverEmail");
            alias(node, "approver_name", "approverName");
            alias(node, "decision_notes", "decisionNotes");
            alias(node, "decided_at", "decidedAt");
            alias(node, "created_at", "createdAt");
            alias(node, "updated_at", "updatedAt");
            node.put("requisitionId", req.getId());
            node.put("companyId", req.getCompanyId());
            try { result.add(mapper.treeToValue(node, ApprovalStageSnapshot.class)); }
            catch (Exception ex) { throw new IllegalStateException("Invalid approval chain for requisition " + req.getId(), ex); }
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
}
