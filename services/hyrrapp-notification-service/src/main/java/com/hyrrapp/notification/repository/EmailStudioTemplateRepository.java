package com.hyrrapp.notification.repository;

import com.hyrrapp.notification.entity.EmailStudioTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EmailStudioTemplateRepository extends JpaRepository<EmailStudioTemplate, Long> {

    Optional<EmailStudioTemplate> findByTemplateKeyAndLocale(String templateKey, String locale);

    List<EmailStudioTemplate> findByTemplateKeyOrderByLocaleAsc(String templateKey);

    List<EmailStudioTemplate> findAllByOrderByTemplateKeyAscLocaleAsc();
}

