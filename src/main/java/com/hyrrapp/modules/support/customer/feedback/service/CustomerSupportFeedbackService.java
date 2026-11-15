package com.hyrrapp.modules.support.customer.feedback.service;

import com.hyrrapp.modules.support.customer.feedback.dto.*;

public interface CustomerSupportFeedbackService {

    CustomerSupportPreferencesDto getPreferences(Long userId);

    CustomerSupportPreferencesDto updatePreferences(Long userId, UpdateCustomerSupportPreferencesRequest request);

    SupportFeedbackEligibilityDto checkFeedbackEligibility(String publicReference, Long callerUserId, String callerEmail, boolean isSupportAgent);

    SupportFeedbackRecordDto submitFeedback(String publicReference, SubmitSupportFeedbackRequest request, Long callerUserId, String callerEmail, String callerName, boolean isSupportAgent, String clientIp);

    SupportFeedbackRecordDto getFeedbackForTicket(String publicReference, Long callerUserId, String callerEmail, boolean isSupportAgent);
}

