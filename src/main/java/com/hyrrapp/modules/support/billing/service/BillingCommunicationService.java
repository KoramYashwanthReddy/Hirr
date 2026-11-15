package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;

import java.util.List;

public interface BillingCommunicationService {

    BillingNoteResponse addInternalNote(Long caseId, CreateBillingNoteRequest request, UserPrincipal principal);

    List<BillingNoteResponse> getInternalNotes(Long caseId);

    BillingCommunicationResponse sendCommunication(Long caseId, CreateBillingCommunicationRequest request, UserPrincipal principal);

    List<BillingCommunicationResponse> getCommunications(Long caseId, boolean customerVisibleOnly);
}

