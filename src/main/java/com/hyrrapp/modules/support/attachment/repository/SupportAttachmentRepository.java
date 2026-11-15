package com.hyrrapp.modules.support.attachment.repository;

import com.hyrrapp.modules.support.attachment.entity.SupportAttachmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportAttachmentRepository extends JpaRepository<SupportAttachmentEntity, Long> {

    Optional<SupportAttachmentEntity> findByAttachmentId(String attachmentId);

    List<SupportAttachmentEntity> findByTicketReferenceOrderByCreatedAtDesc(String ticketReference);

    List<SupportAttachmentEntity> findByTicketReferenceAndVisibilityOrderByCreatedAtDesc(
            String ticketReference, String visibility);

    List<SupportAttachmentEntity> findByTicketReferenceAndVisibilityAndStatusOrderByCreatedAtDesc(
            String ticketReference, String visibility, String status);

    List<SupportAttachmentEntity> findByTicketReferenceAndStatusOrderByCreatedAtDesc(
            String ticketReference, String status);

    List<SupportAttachmentEntity> findByMessageIdAndStatus(String messageId, String status);

    List<SupportAttachmentEntity> findByNoteIdAndStatus(String noteId, String status);

    long countByTicketReference(String ticketReference);

    long countByTicketReferenceAndVisibility(String ticketReference, String visibility);
}

