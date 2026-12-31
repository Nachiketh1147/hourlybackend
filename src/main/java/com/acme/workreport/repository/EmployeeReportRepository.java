package com.acme.workreport.repository;

import com.acme.workreport.domain.EmployeeReport;
import com.acme.workreport.domain.ReportStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface EmployeeReportRepository extends JpaRepository<EmployeeReport, Long>, JpaSpecificationExecutor<EmployeeReport> {

    Optional<EmployeeReport> findByEmployeeIdAndPeriodIdAndReportDate(Long employeeId, Long periodId, LocalDate reportDate);

    @EntityGraph(attributePaths = {"employee", "period"})
    Page<EmployeeReport> findAll(org.springframework.data.jpa.domain.Specification<EmployeeReport> spec, Pageable pageable);

    @Query("select r from EmployeeReport r join fetch r.employee e join fetch r.period p "
            + "where p.id = :periodId and r.reportDate = :date and r.status = :status order by e.name asc")
    List<EmployeeReport> findForPeriod(@Param("periodId") Long periodId,
                                       @Param("date") LocalDate date,
                                       @Param("status") ReportStatus status);

    @Query("select r from EmployeeReport r join fetch r.period p where r.employee.id = :employeeId and r.reportDate = :date")
    List<EmployeeReport> findForEmployeeOnDate(@Param("employeeId") Long employeeId, @Param("date") LocalDate date);

    @Query("select r from EmployeeReport r join fetch r.employee join fetch r.period where r.reportDate = :date")
    List<EmployeeReport> findAllForDate(@Param("date") LocalDate date);

    long countByReportDateAndPeriodIdAndStatus(LocalDate date, Long periodId, ReportStatus status);

    long countByReportDateAndStatus(LocalDate date, ReportStatus status);

    /**
     * Race-safe, idempotent: creates a locked MISSED row for every employee that was expected to report
     * and has no row yet. Existing rows (submitted or already missed) are untouched.
     */
    @Modifying(flushAutomatically = true)
    @Query(value = "insert into employee_reports (employee_id, period_id, report_date, status, created_at, updated_at) "
            + "select e.id, cast(:periodId as bigint), cast(:date as date), 'MISSED', now(), now() from employees e "
            + "where e.active = true and e.deleted = false and e.created_at < cast(:deadline as timestamptz) "
            + "on conflict (employee_id, period_id, report_date) do nothing", nativeQuery = true)
    int markMissing(@Param("periodId") Long periodId, @Param("date") LocalDate date, @Param("deadline") Instant deadline);
}
