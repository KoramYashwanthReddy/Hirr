package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.CalendarPrivacyRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CalendarPrivacyRequestRepository extends JpaRepository<CalendarPrivacyRequest, Long> {

    List<CalendarPrivacyRequest> findByTargetEmailIgnoreCaseOrderByCreatedAtDesc(String targetEmail);

    Page<CalendarPrivacyRequest> findByCompanyIdOrderByCreatedAtDesc(Long companyId, Pageable pageable);
}
