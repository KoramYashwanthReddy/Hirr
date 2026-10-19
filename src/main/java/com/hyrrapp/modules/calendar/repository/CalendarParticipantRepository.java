package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.CalendarParticipant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CalendarParticipantRepository extends JpaRepository<CalendarParticipant, Long>, JpaSpecificationExecutor<CalendarParticipant> {

    List<CalendarParticipant> findByEventId(Long eventId);

    List<CalendarParticipant> findByUserId(Long userId);

    Optional<CalendarParticipant> findByEventIdAndEmail(Long eventId, String email);

    Optional<CalendarParticipant> findByEventIdAndUserId(Long eventId, Long userId);

    boolean existsByEventIdAndEmail(Long eventId, String email);

    List<CalendarParticipant> findByEmailIgnoreCase(String email);

    @org.springframework.data.jpa.repository.Query("SELECT COUNT(p) FROM CalendarParticipant p WHERE (:companyId IS NULL OR p.event.calendar.company.id = :companyId)")
    long countParticipantsByCompany(@org.springframework.data.repository.query.Param("companyId") Long companyId);

    @org.springframework.data.jpa.repository.Query("SELECT COUNT(p) FROM CalendarParticipant p WHERE (:companyId IS NULL OR p.event.calendar.company.id = :companyId) AND p.status = :status")
    long countParticipantsByCompanyAndStatus(
            @org.springframework.data.repository.query.Param("companyId") Long companyId,
            @org.springframework.data.repository.query.Param("status") com.hyrrapp.modules.calendar.entity.CalendarParticipantStatus status
    );

    @org.springframework.data.jpa.repository.Query("SELECT COUNT(p) FROM CalendarParticipant p WHERE (:companyId IS NULL OR p.event.calendar.company.id = :companyId) AND p.status = :status AND p.invitedAt >= :start AND p.invitedAt <= :end")
    long countParticipantsByCompanyAndStatusAndDateRange(
            @org.springframework.data.repository.query.Param("companyId") Long companyId,
            @org.springframework.data.repository.query.Param("status") com.hyrrapp.modules.calendar.entity.CalendarParticipantStatus status,
            @org.springframework.data.repository.query.Param("start") java.time.LocalDateTime start,
            @org.springframework.data.repository.query.Param("end") java.time.LocalDateTime end
    );
}
