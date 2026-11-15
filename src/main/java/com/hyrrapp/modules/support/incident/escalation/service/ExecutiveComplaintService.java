package com.hyrrapp.modules.support.incident.escalation.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.escalation.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ExecutiveComplaintService {

    ExecutiveComplaintResponse createComplaint(CreateExecutiveComplaintRequest req, UserPrincipal principal);

    ExecutiveComplaintResponse getComplaintById(Long id, UserPrincipal principal);

    ExecutiveComplaintResponse getComplaintByReference(String reference, UserPrincipal principal);

    Page<ExecutiveComplaintResponse> searchComplaints(String status, String category, String confidentiality, String query, Pageable pageable, UserPrincipal principal);

    ExecutiveComplaintResponse updateComplaint(Long id, UpdateExecutiveComplaintRequest req, UserPrincipal principal);

    ExecutiveComplaintResponse recordOutcome(Long id, RecordComplaintOutcomeRequest req, UserPrincipal principal);

    EscalationNoteResponse addComplaintNote(Long complaintId, CreateInternalNoteRequest req, UserPrincipal principal);

    List<EscalationNoteResponse> getComplaintNotes(Long complaintId, UserPrincipal principal);
}

