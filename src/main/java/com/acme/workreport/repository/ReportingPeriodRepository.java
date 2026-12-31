package com.acme.workreport.repository;

import com.acme.workreport.domain.ReportingPeriod;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReportingPeriodRepository extends JpaRepository<ReportingPeriod, Long> {

    List<ReportingPeriod> findAllByOrderBySortOrderAsc();

    Optional<ReportingPeriod> findByCode(String code);
}
