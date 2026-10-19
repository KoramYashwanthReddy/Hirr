package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.CompanyHoliday;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyHolidayRepository extends JpaRepository<CompanyHoliday, Long> {

    List<CompanyHoliday> findByCompanyIdOrderByHolidayDateAsc(Long companyId);

    List<CompanyHoliday> findByCompanyIdAndHolidayDateBetweenOrderByHolidayDateAsc(Long companyId, LocalDate start, LocalDate end);

    Optional<CompanyHoliday> findByCompanyIdAndHolidayDate(Long companyId, LocalDate date);

    boolean existsByCompanyIdAndHolidayDate(Long companyId, LocalDate date);
}
