package com.hyrrapp.notification.repository;

import com.hyrrapp.notification.entity.EmailStudioTemplateVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EmailStudioTemplateVersionRepository extends JpaRepository<EmailStudioTemplateVersion, Long> {

    List<EmailStudioTemplateVersion> findByTemplateIdOrderByVersionNumberDesc(Long templateId);

    List<EmailStudioTemplateVersion> findByTemplateKeyAndLocaleOrderByVersionNumberDesc(String templateKey, String locale);

    Optional<EmailStudioTemplateVersion> findByTemplateIdAndVersionNumber(Long templateId, Integer versionNumber);

    Optional<EmailStudioTemplateVersion> findByTemplateKeyAndLocaleAndVersionNumber(
            String templateKey, String locale, Integer versionNumber);
}

