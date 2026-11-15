package com.hyrrapp.modules.support.attachment.repository;

import com.hyrrapp.modules.support.attachment.entity.SupportAttachmentEvidenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportAttachmentEvidenceRepository extends JpaRepository<SupportAttachmentEvidenceEntity, Long> {

    Optional<SupportAttachmentEvidenceEntity> findByEvidenceId(String evidenceId);

    List<SupportAttachmentEvidenceEntity> findByAttachmentIdOrderByEventTimestampDesc(String attachmentId);

    List<SupportAttachmentEvidenceEntity> findByTicketReferenceOrderByEventTimestampDesc(String ticketReference);
}
