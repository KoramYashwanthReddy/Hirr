package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.Calendar;
import com.hyrrapp.modules.calendar.entity.CalendarScope;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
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

    List<Calendar> findAllByOwnerUserIdAndIsPrimaryTrue(Long userId);

    List<Calendar> findAllByCompanyIdAndIsPrimaryTrue(Long companyId);

    Optional<Calendar> findFirstByOwnerUserIdAndIsPrimaryTrueOrderByIdAsc(Long userId);

    default Optional<Calendar> findByOwnerUserIdAndIsPrimaryTrue(Long userId) {
        return findFirstByOwnerUserIdAndIsPrimaryTrueOrderByIdAsc(userId);
    }

    Optional<Calendar> findFirstByCompanyIdAndIsPrimaryTrueOrderByIdAsc(Long companyId);

    default Optional<Calendar> findByCompanyIdAndIsPrimaryTrue(Long companyId) {
        return findFirstByCompanyIdAndIsPrimaryTrueOrderByIdAsc(companyId);
    }

    List<Calendar> findByOwnerUserIdAndScope(Long userId, CalendarScope scope);

    List<Calendar> findByScope(CalendarScope scope);

    @Query("SELECT c FROM Calendar c WHERE c.ownerUser.id = :userId OR c.company.id IN :companyIds OR c.scope = 'SYSTEM'")
    List<Calendar> findAccessibleCalendars(@Param("userId") Long userId, @Param("companyIds") List<Long> companyIds);

    default Page<Calendar> findAccessibleCalendars(
            Long userId,
            Collection<Long> companyIds,
            CalendarScope scope,
            Boolean active,
            Pageable pageable
    ) {
        return findAll((Specification<Calendar>) (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            List<Predicate> accessOr = new ArrayList<>();
            if (userId != null) {
                accessOr.add(cb.equal(root.get("ownerUser").get("id"), userId));
            }
            if (companyIds != null && !companyIds.isEmpty()) {
                accessOr.add(root.get("company").get("id").in(companyIds));
            }
            accessOr.add(cb.equal(root.get("scope"), CalendarScope.SYSTEM));
            predicates.add(cb.or(accessOr.toArray(new Predicate[0])));

            if (scope != null) {
                predicates.add(cb.equal(root.get("scope"), scope));
            }
            if (active != null) {
                predicates.add(cb.equal(root.get("isActive"), active));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        }, pageable);
    }

    default Page<Calendar> findAllCalendars(
            CalendarScope scope,
            Boolean active,
            Pageable pageable
    ) {
        return findAll((Specification<Calendar>) (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (scope != null) {
                predicates.add(cb.equal(root.get("scope"), scope));
            }
            if (active != null) {
                predicates.add(cb.equal(root.get("isActive"), active));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        }, pageable);
    }

    boolean existsByOwnerUserIdAndName(Long userId, String name);

    boolean existsByCompanyIdAndName(Long companyId, String name);
}
