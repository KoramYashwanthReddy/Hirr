package com.hyrrapp.modules.recruitment.repository;

import com.hyrrapp.modules.recruitment.entity.RecruitmentCommunicationDeliveryAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RecruitmentCommunicationDeliveryAttemptRepository extends JpaRepository<RecruitmentCommunicationDeliveryAttempt, Long> {

    List<RecruitmentCommunicationDeliveryAttempt> findByCommunicationIdOrderByAttemptNumberAsc(Long communicationId);

    List<RecruitmentCommunicationDeliveryAttempt> findByCompanyId(Long companyId);
}

