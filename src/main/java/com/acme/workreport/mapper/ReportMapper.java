package com.acme.workreport.mapper;

import com.acme.workreport.domain.EmployeeReport;
import com.acme.workreport.domain.ReportingPeriod;
import com.acme.workreport.domain.SubmissionStatus;
import com.acme.workreport.domain.WhatsAppSubmissionLog;
import com.acme.workreport.dto.PeriodResponse;
import com.acme.workreport.dto.ReportResponse;
import com.acme.workreport.dto.SubmissionLogResponse;
import org.springframework.stereotype.Component;

@Component
public class ReportMapper {

    public ReportResponse toResponse(EmployeeReport r, SubmissionStatus whatsappStatus) {
        return new ReportResponse(r.getId(),
                r.getEmployee().getId(), r.getEmployee().getName(), r.getEmployee().getEmail(),
                r.getPeriod().getId(), r.getPeriod().getCode(), r.getPeriod().getName(),
                r.getReportDate(), r.getStatus(), r.getWorkDescription(), r.getSubmittedAt(), whatsappStatus);
    }

    public PeriodResponse toResponse(ReportingPeriod p) {
        return new PeriodResponse(p.getId(), p.getCode(), p.getName(), p.getWorkStart(), p.getWorkEnd(), p.getSubmissionTime());
    }

    public SubmissionLogResponse toResponse(WhatsAppSubmissionLog l) {
        return new SubmissionLogResponse(l.getId(), l.getPeriod().getId(), l.getPeriod().getCode(), l.getPeriod().getName(),
                l.getReportDate(), l.getStatus(), l.getAttempts(), l.getSentChunks(), l.getTotalChunks(),
                l.getSubmittedCount(), l.getMissedCount(), l.getLastError(), l.getNextAttemptAt(), l.getSentAt(),
                l.isWorkspaceCleared());
    }
}
