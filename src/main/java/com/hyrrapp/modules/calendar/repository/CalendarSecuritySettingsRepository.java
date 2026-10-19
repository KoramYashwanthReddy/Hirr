package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.CalendarSecuritySettings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CalendarSecuritySettingsRepository extends JpaRepository<CalendarSecuritySettings, Long> {

    Optional<CalendarSecuritySettings> findByCompanyId(Long companyId);
}
