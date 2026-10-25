package com.hyrrapp.governance.repository;

import com.hyrrapp.governance.model.GovernanceInboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface GovernanceInboxEventRepository extends JpaRepository<GovernanceInboxEvent, String> {

    Optional<GovernanceInboxEvent> findByIdAndStatus(String id, String status);
}
