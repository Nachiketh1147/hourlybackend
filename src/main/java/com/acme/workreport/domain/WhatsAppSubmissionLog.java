package com.acme.workreport.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "whatsapp_submission_logs")
public class WhatsAppSubmissionLog extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "period_id", nullable = false, updatable = false)
    private ReportingPeriod period;

    @Column(name = "report_date", nullable = false, updatable = false)
    private LocalDate reportDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private SubmissionStatus status = SubmissionStatus.PENDING;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "total_chunks", nullable = false)
    private int totalChunks = 1;

    @Column(name = "sent_chunks", nullable = false)
    private int sentChunks;

    @Column(name = "submitted_count", nullable = false)
    private int submittedCount;

    @Column(name = "missed_count", nullable = false)
    private int missedCount;

    /** Immutable snapshot of the consolidated message, so retries always send identical content. */
    @Column(name = "message_body", nullable = false, columnDefinition = "text", updatable = false)
    private String messageBody;

    @Column(name = "whatsapp_message_ids", columnDefinition = "text")
    private String whatsappMessageIds;

    @Column(name = "last_error", columnDefinition = "text")
    private String lastError;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "workspace_cleared", nullable = false)
    private boolean workspaceCleared;

    @Column(name = "sent_at")
    private Instant sentAt;
}
