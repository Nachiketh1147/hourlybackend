package com.acme.workreport.dto;

import com.acme.workreport.domain.SubmissionStatus;

import java.time.Instant;
import java.time.LocalDate;

public record SubmissionLogResponse(Long id,
                                    Long periodId,
                                    String periodCode,
                                    String periodName,
                                    LocalDate reportDate,
                                    SubmissionStatus status,
                                    int attempts,
                                    int sentChunks,
                                    int totalChunks,
                                    int submittedCount,
                                    int missedCount,
                                    String lastError,
                                    Instant nextAttemptAt,
                                    Instant sentAt,
                                    boolean workspaceCleared) {
}
