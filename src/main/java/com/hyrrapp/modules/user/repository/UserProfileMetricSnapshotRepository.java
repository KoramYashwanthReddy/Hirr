package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserProfileMetricSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserProfileMetricSnapshotRepository extends JpaRepository<UserProfileMetricSnapshot, Long> {

    List<UserProfileMetricSnapshot> findByUserIdOrderBySnapshotDateAsc(Long userId);

    List<UserProfileMetricSnapshot> findByUserIdAndSnapshotDateAfterOrderBySnapshotDateAsc(Long userId, LocalDate after);

    Optional<UserProfileMetricSnapshot> findByUserIdAndSnapshotDate(Long userId, LocalDate snapshotDate);
}
