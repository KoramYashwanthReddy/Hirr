package com.hyrrapp.modules.hiringmanager.dto;

import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.hiringmanager.entity.CompanyRequisitionWorkflowTemplate;
import com.hyrrapp.modules.hiringmanager.entity.JobRequisition;
import com.hyrrapp.modules.hiringmanager.entity.JobRequisitionAudit;
import com.hyrrapp.modules.hiringmanager.entity.RequisitionApprovalStage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class RequisitionDtoMapper {

    private RequisitionDtoMapper() {}

    public static RequisitionResponse toResponse(JobRequisition req, Long currentUserId, CompanyRole userCompanyRole, boolean isPlatformAdmin) {
        return toResponse(req, Collections.emptyList(), currentUserId, userCompanyRole, isPlatformAdmin);
    }

    public static RequisitionResponse toResponse(
            JobRequisition req,
            List<RequisitionApprovalStage> stages,
            Long currentUserId,
            CompanyRole userCompanyRole,
            boolean isPlatformAdmin) {

        if (req == null) return null;

        List<String> allowedActions = calculateAllowedActions(req, currentUserId, userCompanyRole, isPlatformAdmin);

        int approvedCount = req.getHeadcountApproved() != null ? req.getHeadcountApproved() : (req.getOpeningsCount() != null ? req.getOpeningsCount() : 1);
        int filledCount = req.getHeadcountFilled() != null ? req.getHeadcountFilled() : 0;
        int remainingCount = Math.max(0, approvedCount - filledCount);

        List<RequisitionApprovalStageDto> stageDtos = (stages != null && !stages.isEmpty())
                ? stages.stream().map(RequisitionDtoMapper::toStageDto).toList()
                : null;

        return RequisitionResponse.builder()
                .id(req.getId())
                .requisitionNumber(req.getRequisitionNumber())
                .companyId(req.getCompanyId())
                .companyName(req.getCompanyName())
                .department(req.getDepartment())
                .hiringManagerId(req.getHiringManagerId())
                .hiringManagerName(req.getHiringManagerName())
                .hiringManagerEmail(req.getHiringManagerEmail())
                .title(req.getTitle())
                .justification(req.getJustification())
                .employmentType(req.getEmploymentType())
                .workArrangement(req.getWorkArrangement())
                .location(req.getLocation())
                .openingsCount(req.getOpeningsCount())
                .headcountApproved(approvedCount)
                .headcountFilled(filledCount)
                .remainingHeadcount(remainingCount)
                .allocatedBudget(req.getAllocatedBudget())
                .currency(req.getCurrency() != null ? req.getCurrency() : "USD")
                .minSalary(req.getMinSalary())
                .maxSalary(req.getMaxSalary())
                .minExperienceYears(req.getMinExperienceYears())
                .maxExperienceYears(req.getMaxExperienceYears())
                .educationRequirements(req.getEducationRequirements())
                .team(req.getTeam())
                .currentApprovalStage(req.getCurrentApprovalStage() != null ? req.getCurrentApprovalStage() : 0)
                .totalApprovalStages(req.getTotalApprovalStages() != null ? req.getTotalApprovalStages() : 0)
                .experienceLevel(req.getExperienceLevel())
                .salaryRange(req.getSalaryRange())
                .requiredSkills(req.getRequiredSkills())
                .preferredQualifications(req.getPreferredQualifications())
                .targetHiringDate(req.getTargetHiringDate())
                .priority(req.getPriority())
                .status(req.getStatus())
                .approvalPolicy(req.getApprovalPolicy())
                .jobPostingId(req.getJobPostingId())
                .assignedRecruiterId(req.getAssignedRecruiterId())
                .assignedRecruiterName(req.getAssignedRecruiterName())
                .reviewerId(req.getReviewerId())
                .reviewerName(req.getReviewerName())
                .reviewerNotes(req.getReviewerNotes())
                .changesFeedback(req.getChangesFeedback())
                .submittedAt(req.getSubmittedAt())
                .decisionAt(req.getDecisionAt())
                .createdAt(req.getCreatedAt())
                .updatedAt(req.getUpdatedAt())
                .version(req.getVersion())
                .approvalStages(stageDtos)
                .allowedActions(allowedActions)
                .build();
    }

    public static RequisitionApprovalStageDto toStageDto(RequisitionApprovalStage stage) {
        if (stage == null) return null;
        return RequisitionApprovalStageDto.builder()
                .id(stage.getId())
                .requisitionId(stage.getRequisitionId())
                .companyId(stage.getCompanyId())
                .stageOrder(stage.getStageOrder())
                .stageName(stage.getStageName())
                .approverRole(stage.getApproverRole())
                .approverUserId(stage.getApproverUserId())
                .approverEmail(stage.getApproverEmail())
                .approverName(stage.getApproverName())
                .status(stage.getStatus())
                .decisionNotes(stage.getDecisionNotes())
                .deadline(stage.getDeadline())
                .decidedAt(stage.getDecidedAt())
                .createdAt(stage.getCreatedAt())
                .updatedAt(stage.getUpdatedAt())
                .version(stage.getVersion())
                .build();
    }

    public static CompanyRequisitionWorkflowTemplateDto toTemplateDto(CompanyRequisitionWorkflowTemplate template) {
        if (template == null) return null;
        return CompanyRequisitionWorkflowTemplateDto.builder()
                .id(template.getId())
                .companyId(template.getCompanyId())
                .name(template.getName())
                .department(template.getDepartment())
                .isDefault(template.getIsDefault())
                .stagesJson(template.getStagesJson())
                .createdAt(template.getCreatedAt())
                .updatedAt(template.getUpdatedAt())
                .version(template.getVersion())
                .build();
    }

    public static RequisitionAuditDto toAuditDto(JobRequisitionAudit audit) {
        if (audit == null) return null;
        return RequisitionAuditDto.builder()
                .id(audit.getId())
                .requisitionId(audit.getRequisitionId())
                .requisitionNumber(audit.getRequisitionNumber())
                .companyId(audit.getCompanyId())
                .action(audit.getAction())
                .previousStatus(audit.getPreviousStatus())
                .newStatus(audit.getNewStatus())
                .actorId(audit.getActorId())
                .actorName(audit.getActorName())
                .actorEmail(audit.getActorEmail())
                .actorRole(audit.getActorRole())
                .notes(audit.getNotes())
                .timestamp(audit.getTimestamp())
                .build();
    }

    private static List<String> calculateAllowedActions(JobRequisition req, Long currentUserId, CompanyRole role, boolean isPlatformAdmin) {
        List<String> actions = new ArrayList<>();
        actions.add("view");

        boolean isRequester = currentUserId != null && currentUserId.equals(req.getHiringManagerId());
        boolean isApprover = isPlatformAdmin || role == CompanyRole.COMPANY_OWNER || role == CompanyRole.COMPANY_ADMIN;

        String status = (req.getStatus() != null ? req.getStatus() : "").toUpperCase();

        switch (status) {
            case "DRAFT":
                if (isRequester || isApprover) {
                    actions.add("edit");
                    actions.add("submit");
                    actions.add("cancel");
                }
                break;

            case "CHANGES_REQUESTED":
                if (isRequester || isApprover) {
                    actions.add("edit");
                    actions.add("resubmit");
                    actions.add("cancel");
                }
                break;

            case "SUBMITTED":
                if (isApprover) {
                    actions.add("start_review");
                    actions.add("approve");
                    actions.add("reject");
                    actions.add("request_changes");
                }
                if (isRequester || isApprover) {
                    actions.add("cancel");
                }
                break;

            case "UNDER_REVIEW":
                if (isApprover) {
                    actions.add("approve");
                    actions.add("reject");
                    actions.add("request_changes");
                }
                if (isRequester || isApprover) {
                    actions.add("cancel");
                }
                break;

            case "APPROVED":
                if (req.getJobPostingId() == null) {
                    actions.add("convert_job");
                } else {
                    actions.add("view_job");
                }
                if (isApprover || isRequester) {
                    actions.add("close");
                }
                break;

            default:
                // REJECTED, CANCELLED, CLOSED - view only
                break;
        }

        return actions;
    }
}
