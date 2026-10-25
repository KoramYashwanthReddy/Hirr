package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.UserWorkingHours;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.DayOfWeek;
import java.util.Collection;
import java.util.List;

@Repository
public interface UserWorkingHoursRepository extends JpaRepository<UserWorkingHours, Long> {

    @Query("SELECT u FROM UserWorkingHours u WHERE u.user.id = :userId")
    List<UserWorkingHours> findByUserId(@Param("userId") Long userId);

    @Query("SELECT u FROM UserWorkingHours u WHERE u.user.id = :userId ORDER BY u.dayOfWeek ASC, u.startTime ASC")
    List<UserWorkingHours> findByUserIdOrderByDayOfWeekAscStartTimeAsc(@Param("userId") Long userId);

    @Query("SELECT u FROM UserWorkingHours u WHERE u.user.id = :userId AND u.isActive = true ORDER BY u.dayOfWeek ASC, u.startTime ASC")
    List<UserWorkingHours> findByUserIdAndIsActiveTrueOrderByDayOfWeekAscStartTimeAsc(@Param("userId") Long userId);

    @Query("SELECT u FROM UserWorkingHours u WHERE u.user.id = :userId AND u.dayOfWeek = :dayOfWeek AND u.isActive = true ORDER BY u.startTime ASC")
    List<UserWorkingHours> findByUserIdAndDayOfWeekAndIsActiveTrueOrderByStartTimeAsc(@Param("userId") Long userId, @Param("dayOfWeek") DayOfWeek dayOfWeek);

    @Query("SELECT u FROM UserWorkingHours u WHERE u.user.id IN :userIds AND u.isActive = true")
    List<UserWorkingHours> findByUserIdInAndIsActiveTrue(@Param("userIds") Collection<Long> userIds);

    @Modifying
    @Query("DELETE FROM UserWorkingHours w WHERE w.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
