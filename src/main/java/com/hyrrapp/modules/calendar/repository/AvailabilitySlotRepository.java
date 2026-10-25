package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.AvailabilitySlot;
import com.hyrrapp.modules.calendar.entity.AvailabilityStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface AvailabilitySlotRepository extends JpaRepository<AvailabilitySlot, Long> {

    @Query("SELECT s FROM AvailabilitySlot s WHERE s.user.id = :userId")
    List<AvailabilitySlot> findByUserId(@Param("userId") Long userId);

    @Query("SELECT s FROM AvailabilitySlot s WHERE s.user.id = :userId " +
           "AND s.startTime >= :from AND s.endTime <= :to")
    List<AvailabilitySlot> findByUserIdAndStartTimeGreaterThanEqualAndEndTimeLessThanEqual(
            @Param("userId") Long userId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    @Query("SELECT s FROM AvailabilitySlot s WHERE s.user.id = :userId AND s.status = :status")
    List<AvailabilitySlot> findByUserIdAndStatus(@Param("userId") Long userId, @Param("status") AvailabilityStatus status);

    @Query("SELECT s FROM AvailabilitySlot s WHERE s.user.id = :userId " +
           "AND s.startTime < :end AND s.endTime > :start")
    List<AvailabilitySlot> findOverlappingSlots(
            @Param("userId") Long userId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    @org.springframework.data.jpa.repository.Modifying
    @Query("DELETE FROM AvailabilitySlot s WHERE s.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);

    @Query("SELECT s FROM AvailabilitySlot s WHERE s.externalEventId = :externalEventId")
    List<AvailabilitySlot> findByExternalEventId(@Param("externalEventId") String externalEventId);

    @org.springframework.data.jpa.repository.Modifying
    @Query("DELETE FROM AvailabilitySlot s WHERE s.externalEventId = :externalEventId")
    void deleteByExternalEventId(@Param("externalEventId") String externalEventId);
}
