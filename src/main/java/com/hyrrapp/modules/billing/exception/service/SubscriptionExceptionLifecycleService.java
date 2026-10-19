package com.hyrrapp.modules.billing.exception.service;

import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionCategory;
import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionStatus;
import com.hyrrapp.modules.billing.exception.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface SubscriptionExceptionLifecycleService {

    SubscriptionExceptionDto createExceptionDraft(CreateSubscriptionExceptionRequest request, Authentication auth);

    SubscriptionExceptionDto updateExceptionDraft(Long exceptionId, UpdateSubscriptionExceptionRequest request, Authentication auth);

    SubscriptionExceptionDto submitForApproval(Long exceptionId, SubmitSubscriptionExceptionRequest request, Authentication auth);

    SubscriptionExceptionDto reviewException(Long exceptionId, ReviewSubscriptionExceptionRequest request, Authentication auth);

    SubscriptionExceptionDto approveException(Long exceptionId, ApproveSubscriptionExceptionRequest request, Authentication auth);

    SubscriptionExceptionDto rejectException(Long exceptionId, RejectSubscriptionExceptionRequest request, Authentication auth);

    SubscriptionExceptionDto cancelException(Long exceptionId, Authentication auth);

    SubscriptionExceptionDto revokeException(Long exceptionId, RevokeSubscriptionExceptionRequest request, Authentication auth);

    SubscriptionExceptionDto retryApplication(Long exceptionId, Authentication auth);

    SubscriptionExceptionDto getExceptionById(Long exceptionId, Authentication auth);

    Page<SubscriptionExceptionDto> listExceptions(Long companyId, SubscriptionExceptionStatus status, SubscriptionExceptionCategory category, String search, Pageable pageable, Authentication auth);

    List<SubscriptionExceptionApprovalDto> getExceptionApprovals(Long exceptionId, Authentication auth);

    List<SubscriptionExceptionHistoryDto> getExceptionHistory(Long exceptionId, Authentication auth);

    SubscriptionExceptionDashboardSummaryDto getDashboardSummary(Authentication auth);

    SubscriptionExceptionPreviewResponse previewException(SubscriptionExceptionPreviewRequest request, Authentication auth);

    void processScheduledActivations();

    void processExpirations();
}
