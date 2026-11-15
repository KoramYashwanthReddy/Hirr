package com.hyrrapp.modules.support.notes.service;

import com.hyrrapp.modules.support.notes.dto.CreateInternalNoteRequest;
import com.hyrrapp.modules.support.notes.dto.InternalNoteDto;
import com.hyrrapp.modules.support.notes.dto.InternalNotesSummaryDto;

import java.util.List;

public interface SupportInternalNoteService {

    InternalNoteDto createInternalNote(
            String ticketReference,
            CreateInternalNoteRequest request,
            Long authorId,
            String authorEmail,
            String authorName,
            String authorRole,
            String callerCompanyId);

    InternalNoteDto replyToInternalNote(
            String ticketReference,
            Long parentNoteId,
            CreateInternalNoteRequest request,
            Long authorId,
            String authorEmail,
            String authorName,
            String authorRole,
            String callerCompanyId);

    List<InternalNoteDto> getInternalNotes(
            String ticketReference,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String callerCompanyId);

    InternalNoteDto getInternalNoteById(
            String ticketReference,
            Long noteId,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String callerCompanyId);

    InternalNotesSummaryDto getInternalNotesSummary(
            String ticketReference,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String callerCompanyId);
}

