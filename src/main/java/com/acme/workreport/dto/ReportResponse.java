package com.acme.workreport.dto;

import com.acme.workreport.domain.ReportStatus;
import com.acme.workreport.domain.SubmissionStatus;

import java.time.Instant;
import java.time.LocalDate;

public record ReportResponse(Long id,
                             Long employeeId,
                             String employeeName,
                             String employeeEmail,
                             Long periodId,
                             String periodCode,
                             String periodName,
                             LocalDate reportDate,
                             ReportStatus status,
                             String workDescription,
                             Instant submittedAt,
                             /** Admin views only: delivery status of the consolidated WhatsApp message for this period. */
                             SubmissionStatus whatsappStatus) {
}
