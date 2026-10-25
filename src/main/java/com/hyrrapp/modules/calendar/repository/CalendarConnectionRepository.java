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

    @org.springframework.data.jpa.repository.Query("SELECT c FROM CalendarConnection c WHERE c.user.id = :userId")
    List<CalendarConnection> findByUserId(@org.springframework.data.repository.query.Param("userId") Long userId);

    @org.springframework.data.jpa.repository.Query("SELECT c FROM CalendarConnection c WHERE c.id = :id AND c.user.id = :userId")
    Optional<CalendarConnection> findByIdAndUserId(@org.springframework.data.repository.query.Param("id") Long id, @org.springframework.data.repository.query.Param("userId") Long userId);

    @org.springframework.data.jpa.repository.Query("SELECT c FROM CalendarConnection c WHERE c.user.id = :userId AND c.provider = :provider")
    Optional<CalendarConnection> findByUserIdAndProvider(@org.springframework.data.repository.query.Param("userId") Long userId, @org.springframework.data.repository.query.Param("provider") CalendarProvider provider);

    @org.springframework.data.jpa.repository.Query("SELECT c FROM CalendarConnection c WHERE c.user.id = :userId AND c.provider = :provider AND c.status = :status")
    Optional<CalendarConnection> findByUserIdAndProviderAndStatus(@org.springframework.data.repository.query.Param("userId") Long userId, @org.springframework.data.repository.query.Param("provider") CalendarProvider provider, @org.springframework.data.repository.query.Param("status") CalendarConnectionStatus status);

    @org.springframework.data.jpa.repository.Query("SELECT CASE WHEN COUNT(c) > 0 THEN true ELSE false END FROM CalendarConnection c WHERE c.user.id = :userId AND c.provider = :provider AND c.status = :status")
    boolean existsByUserIdAndProviderAndStatus(@org.springframework.data.repository.query.Param("userId") Long userId, @org.springframework.data.repository.query.Param("provider") CalendarProvider provider, @org.springframework.data.repository.query.Param("status") CalendarConnectionStatus status);

    long countByStatus(CalendarConnectionStatus status);

    long countByProvider(CalendarProvider provider);

    long countByProviderAndStatus(CalendarProvider provider, CalendarConnectionStatus status);

    List<CalendarConnection> findByProvider(CalendarProvider provider);

    List<CalendarConnection> findByStatus(CalendarConnectionStatus status);

    List<CalendarConnection> findByProviderAndStatus(CalendarProvider provider, CalendarConnectionStatus status);

    List<CalendarConnection> findByStatusAndSyncEnabledTrue(CalendarConnectionStatus status);

    long countByLastSyncErrorIsNotNull();
}
