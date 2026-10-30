package com.hyrrapp.modules.recruitment.service;

import com.hyrrapp.modules.recruitment.dto.RecruitmentWorkflowActionRequest;
import com.hyrrapp.modules.recruitment.dto.RecruitmentWorkflowExecutionResultDto;
import com.hyrrapp.modules.recruitment.dto.RecruitmentWorkflowRuleDto;

import java.util.List;

public interface RecruitmentWorkflowAutomationService {

    List<RecruitmentWorkflowRuleDto> getWorkflowRules(Long companyId);

    RecruitmentWorkflowExecutionResultDto executeWorkflowAction(Long companyId, RecruitmentWorkflowActionRequest request, String username);
}

