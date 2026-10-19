package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.Calendar;
import com.hyrrapp.modules.calendar.entity.CalendarScope;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CalendarRepository extends JpaRepository<Calendar, Long>, JpaSpecificationExecutor<Calendar> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Calendar c WHERE c.id = :id")
    Optional<Calendar> findByIdForUpdate(@Param("id") Long id);

    List<Calendar> findByOwnerUserId(Long userId);

    List<Calendar> findByCompanyId(Long companyId);

    Optional<Calendar> findByOwnerUserIdAndIsPrimaryTrue(Long userId);

    Optional<Calendar> findByCompanyIdAndIsPrimaryTrue(Long companyId);

    List<Calendar> findByOwnerUserIdAndScope(Long userId, CalendarScope scope);

    List<Calendar> findByScope(CalendarScope scope);

    @Query("SELECT c FROM Calendar c WHERE c.ownerUser.id = :userId OR c.company.id IN :companyIds OR c.scope = 'SYSTEM'")
    List<Calendar> findAccessibleCalendars(@Param("userId") Long userId, @Param("companyIds") List<Long> companyIds);

    @Query("SELECT c FROM Calendar c WHERE (c.ownerUser.id = :userId OR c.company.id IN :companyIds OR c.scope = 'SYSTEM') " +
           "AND (:scope IS NULL OR c.scope = :scope) " +
           "AND (:active IS NULL OR c.isActive = :active)")
    Page<Calendar> findAccessibleCalendars(
            @Param("userId") Long userId,
            @Param("companyIds") Collection<Long> companyIds,
            @Param("scope") CalendarScope scope,
            @Param("active") Boolean active,
            Pageable pageable
    );

    @Query("SELECT c FROM Calendar c WHERE (:scope IS NULL OR c.scope = :scope) " +
           "AND (:active IS NULL OR c.isActive = :active)")
    Page<Calendar> findAllCalendars(
            @Param("scope") CalendarScope scope,
            @Param("active") Boolean active,
            Pageable pageable
    );

    boolean existsByOwnerUserIdAndName(Long userId, String name);

    boolean existsByCompanyIdAndName(Long companyId, String name);
}
