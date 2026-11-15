package com.hyrrapp.modules.support.omnichannel.repository;

import com.hyrrapp.modules.support.omnichannel.entity.OmnichannelHandoffEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OmnichannelHandoffRepository extends JpaRepository<OmnichannelHandoffEntity, Long> {
    List<OmnichannelHandoffEntity> findByTicketReferenceOrderByCreatedAtAsc(String ticketReference);
}

