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

    @org.springframework.data.jpa.repository.Query("SELECT COUNT(p) FROM CalendarParticipant p WHERE p.event.calendar.company.id = :companyId")
    long countParticipantsByCompanyId(@org.springframework.data.repository.query.Param("companyId") Long companyId);

    default long countParticipantsByCompany(Long companyId) {
        return companyId != null ? countParticipantsByCompanyId(companyId) : count();
    }

    @org.springframework.data.jpa.repository.Query("SELECT COUNT(p) FROM CalendarParticipant p WHERE p.event.calendar.company.id = :companyId AND p.status = :status")
    long countParticipantsByCompanyIdAndStatus(
            @org.springframework.data.repository.query.Param("companyId") Long companyId,
            @org.springframework.data.repository.query.Param("status") com.hyrrapp.modules.calendar.entity.CalendarParticipantStatus status
    );

    @org.springframework.data.jpa.repository.Query("SELECT COUNT(p) FROM CalendarParticipant p WHERE p.status = :status")
    long countParticipantsByStatusOnly(
            @org.springframework.data.repository.query.Param("status") com.hyrrapp.modules.calendar.entity.CalendarParticipantStatus status
    );

    default long countParticipantsByCompanyAndStatus(
            Long companyId,
            com.hyrrapp.modules.calendar.entity.CalendarParticipantStatus status
    ) {
        return companyId != null ? countParticipantsByCompanyIdAndStatus(companyId, status) : countParticipantsByStatusOnly(status);
    }

    @org.springframework.data.jpa.repository.Query("SELECT COUNT(p) FROM CalendarParticipant p WHERE p.event.calendar.company.id = :companyId AND p.status = :status AND p.invitedAt >= :start AND p.invitedAt <= :end")
    long countParticipantsByCompanyIdAndStatusAndDateRange(
            @org.springframework.data.repository.query.Param("companyId") Long companyId,
            @org.springframework.data.repository.query.Param("status") com.hyrrapp.modules.calendar.entity.CalendarParticipantStatus status,
            @org.springframework.data.repository.query.Param("start") java.time.LocalDateTime start,
            @org.springframework.data.repository.query.Param("end") java.time.LocalDateTime end
    );

    @org.springframework.data.jpa.repository.Query("SELECT COUNT(p) FROM CalendarParticipant p WHERE p.status = :status AND p.invitedAt >= :start AND p.invitedAt <= :end")
    long countParticipantsByStatusAndDateRangeOnly(
            @org.springframework.data.repository.query.Param("status") com.hyrrapp.modules.calendar.entity.CalendarParticipantStatus status,
            @org.springframework.data.repository.query.Param("start") java.time.LocalDateTime start,
            @org.springframework.data.repository.query.Param("end") java.time.LocalDateTime end
    );

    default long countParticipantsByCompanyAndStatusAndDateRange(
            Long companyId,
            com.hyrrapp.modules.calendar.entity.CalendarParticipantStatus status,
            java.time.LocalDateTime start,
            java.time.LocalDateTime end
    ) {
        return companyId != null
                ? countParticipantsByCompanyIdAndStatusAndDateRange(companyId, status, start, end)
                : countParticipantsByStatusAndDateRangeOnly(status, start, end);
    }
}
