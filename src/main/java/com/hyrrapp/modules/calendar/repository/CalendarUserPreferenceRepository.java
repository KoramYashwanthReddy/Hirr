package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.CalendarUserPreference;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CalendarUserPreferenceRepository extends JpaRepository<CalendarUserPreference, Long> {

    Optional<CalendarUserPreference> findByUserId(Long userId);

    Optional<CalendarUserPreference> findByUserEmail(String email);

    boolean existsByUserId(Long userId);
}
