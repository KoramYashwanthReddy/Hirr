package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.CalendarConnection;
import com.hyrrapp.modules.calendar.entity.CalendarConnectionStatus;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CalendarConnectionRepository extends JpaRepository<CalendarConnection, Long> {

    List<CalendarConnection> findByUserId(Long userId);

    Optional<CalendarConnection> findByIdAndUserId(Long id, Long userId);

    Optional<CalendarConnection> findByUserIdAndProvider(Long userId, CalendarProvider provider);

    Optional<CalendarConnection> findByUserIdAndProviderAndStatus(Long userId, CalendarProvider provider, CalendarConnectionStatus status);

    boolean existsByUserIdAndProviderAndStatus(Long userId, CalendarProvider provider, CalendarConnectionStatus status);

    long countByStatus(CalendarConnectionStatus status);

    long countByProvider(CalendarProvider provider);

    long countByProviderAndStatus(CalendarProvider provider, CalendarConnectionStatus status);

    List<CalendarConnection> findByProvider(CalendarProvider provider);

    List<CalendarConnection> findByStatus(CalendarConnectionStatus status);

    List<CalendarConnection> findByProviderAndStatus(CalendarProvider provider, CalendarConnectionStatus status);

    List<CalendarConnection> findByStatusAndSyncEnabledTrue(CalendarConnectionStatus status);

    long countByLastSyncErrorIsNotNull();
}
