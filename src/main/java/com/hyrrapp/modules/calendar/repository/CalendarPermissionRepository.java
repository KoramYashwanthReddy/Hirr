package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.CalendarPermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CalendarPermissionRepository extends JpaRepository<CalendarPermission, Long>, JpaSpecificationExecutor<CalendarPermission> {

    List<CalendarPermission> findByCalendarId(Long calendarId);

    List<CalendarPermission> findByGranteeUserId(Long userId);

    Optional<CalendarPermission> findByCalendarIdAndGranteeUserId(Long calendarId, Long userId);

    boolean existsByCalendarIdAndGranteeUserId(Long calendarId, Long userId);
}
