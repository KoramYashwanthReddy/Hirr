package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.UserAvailabilityException;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

@Repository
public interface UserAvailabilityExceptionRepository extends JpaRepository<UserAvailabilityException, Long> {

    List<UserAvailabilityException> findByUserIdAndExceptionDateBetweenOrderByExceptionDateAscStartTimeAsc(
            Long userId, LocalDate fromDate, LocalDate toDate
    );

    List<UserAvailabilityException> findByUserIdAndExceptionDateOrderByStartTimeAsc(Long userId, LocalDate date);

    List<UserAvailabilityException> findByUserIdInAndExceptionDateBetween(
            Collection<Long> userIds, LocalDate fromDate, LocalDate toDate
    );

    List<UserAvailabilityException> findByUserIdOrderByExceptionDateAsc(Long userId);

    @Modifying
    @Query("DELETE FROM UserAvailabilityException e WHERE e.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
