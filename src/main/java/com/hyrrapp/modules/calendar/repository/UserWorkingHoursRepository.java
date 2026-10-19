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

    List<UserWorkingHours> findByUserId(Long userId);

    List<UserWorkingHours> findByUserIdOrderByDayOfWeekAscStartTimeAsc(Long userId);

    List<UserWorkingHours> findByUserIdAndIsActiveTrueOrderByDayOfWeekAscStartTimeAsc(Long userId);

    List<UserWorkingHours> findByUserIdAndDayOfWeekAndIsActiveTrueOrderByStartTimeAsc(Long userId, DayOfWeek dayOfWeek);

    List<UserWorkingHours> findByUserIdInAndIsActiveTrue(Collection<Long> userIds);

    @Modifying
    @Query("DELETE FROM UserWorkingHours w WHERE w.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
