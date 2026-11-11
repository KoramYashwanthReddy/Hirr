package com.hyrrapp.modules.screening.repository;

import com.hyrrapp.modules.screening.entity.EmailDomainClassificationEntity;
import com.hyrrapp.modules.screening.model.DomainClassification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface EmailDomainClassificationRepository extends JpaRepository<EmailDomainClassificationEntity, Long> {

    Optional<EmailDomainClassificationEntity> findByDomainIgnoreCase(String domain);

    boolean existsByDomainIgnoreCase(String domain);

    Page<EmailDomainClassificationEntity> findByActiveTrue(Pageable pageable);

    Page<EmailDomainClassificationEntity> findByClassification(DomainClassification classification, Pageable pageable);

    Page<EmailDomainClassificationEntity> findByDomainContainingIgnoreCase(String domainQuery, Pageable pageable);
}

