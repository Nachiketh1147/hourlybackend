package com.acme.workreport.repository;

import com.acme.workreport.domain.SubmissionStatus;
import com.acme.workreport.domain.WhatsAppSubmissionLog;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface WhatsAppSubmissionLogRepository extends JpaRepository<WhatsAppSubmissionLog, Long>, JpaSpecificationExecutor<WhatsAppSubmissionLog> {

    @EntityGraph(attributePaths = "period")
    Optional<WhatsAppSubmissionLog> findByPeriodIdAndReportDate(Long periodId, LocalDate reportDate);

    @EntityGraph(attributePaths = "period")
    List<WhatsAppSubmissionLog> findByReportDate(LocalDate reportDate);

    @EntityGraph(attributePaths = "period")
    List<WhatsAppSubmissionLog> findByReportDateIn(Collection<LocalDate> dates);

    @EntityGraph(attributePaths = "period")
    List<WhatsAppSubmissionLog> findByStatusIn(Collection<SubmissionStatus> statuses);

    @EntityGraph(attributePaths = "period")
    List<WhatsAppSubmissionLog> findByReportDateBetweenOrderByReportDateDescPeriodSortOrderDesc(LocalDate from, LocalDate to);

    @EntityGraph(attributePaths = "period")
    Optional<WhatsAppSubmissionLog> findWithPeriodById(Long id);

    /**
     * Atomic claim: only one worker (even across instances) can move a log into IN_PROGRESS.
     * Claimable: PENDING/FAILED whose retry time has come, or an IN_PROGRESS whose lock expired (crashed worker).
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update WhatsAppSubmissionLog l set l.status = :inProgress, l.lockedUntil = :lockUntil, "
            + "l.attempts = l.attempts + 1, l.updatedAt = :now "
            + "where l.id = :id and ("
            + "(l.status in :ready and (l.nextAttemptAt is null or l.nextAttemptAt <= :now)) "
            + "or (l.status = :inProgress and l.lockedUntil < :now))")
    int claim(@Param("id") Long id,
              @Param("now") Instant now,
              @Param("lockUntil") Instant lockUntil,
              @Param("inProgress") SubmissionStatus inProgress,
              @Param("ready") Collection<SubmissionStatus> ready);
}
