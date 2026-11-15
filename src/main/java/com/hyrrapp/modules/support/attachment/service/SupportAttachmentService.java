package com.hyrrapp.modules.support.attachment.service;

import com.hyrrapp.modules.support.attachment.dto.AttachmentSummaryDto;
import com.hyrrapp.modules.support.attachment.dto.SupportAttachmentDto;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface SupportAttachmentService {

    SupportAttachmentDto uploadAttachment(
            String ticketReference,
            MultipartFile file,
            String messageId,
            String noteId,
            String requestedVisibility,
            Long callerUserId,
            String callerEmail,
            String callerName,
            String callerRole,
            boolean isSupportStaff,
            String companyScope);

    List<SupportAttachmentDto> getTicketAttachments(
            String ticketReference,
            String messageId,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope);

    SupportAttachmentDto getAttachmentMetadata(
            String attachmentId,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope);

    byte[] downloadAttachment(
            String attachmentId,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope);

    SupportAttachmentDto deleteAttachment(
            String attachmentId,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope);

    AttachmentSummaryDto getTicketAttachmentSummary(
            String ticketReference,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope);

    SupportAttachmentDto rescanAttachment(
            String attachmentId,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope);
}

