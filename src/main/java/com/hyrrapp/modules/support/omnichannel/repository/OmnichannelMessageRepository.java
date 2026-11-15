package com.hyrrapp.modules.support.omnichannel.repository;

import com.hyrrapp.modules.support.omnichannel.entity.OmnichannelMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OmnichannelMessageRepository extends JpaRepository<OmnichannelMessageEntity, Long> {
    Optional<OmnichannelMessageEntity> findByMessageId(String messageId);
    Optional<OmnichannelMessageEntity> findByIdempotencyKey(String idempotencyKey);
    Optional<OmnichannelMessageEntity> findByChannelIdAndExternalMessageId(String channelId, String externalMessageId);
    List<OmnichannelMessageEntity> findByTicketReferenceOrderByCreatedAtAsc(String ticketReference);
}

