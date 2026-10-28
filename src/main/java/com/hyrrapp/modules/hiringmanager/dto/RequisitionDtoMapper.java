package com.hyrrapp.modules.hiringmanager.dto;

import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.hiringmanager.entity.JobRequisition;
import com.hyrrapp.modules.hiringmanager.entity.JobRequisitionAudit;

import java.util.ArrayList;
import java.util.List;

public final class RequisitionDtoMapper {

    private RequisitionDtoMapper() {}

    public static RequisitionResponse toResponse(JobRequisition req, Long currentUserId, CompanyRole userCompanyRole, boolean isPlatformAdmin) {
        if (req == null) return null;

        List<String> allowedActions = calculateAllowedActions(req, currentUserId, userCompanyRole, isPlatformAdmin);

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
                .allowedActions(allowedActions)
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
                break;

            default:
                // REJECTED, CANCELLED - view only
                break;
        }

        return actions;
    }
}
