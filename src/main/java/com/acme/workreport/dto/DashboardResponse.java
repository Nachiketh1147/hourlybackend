package com.acme.workreport.dto;

import java.time.Instant;
import java.util.List;

public record DashboardResponse(Instant serverTime,
                                String timezone,
                                boolean workingDay,
                                long totalEmployees,
                                long submittedReports,
                                long missedReports,
                                long pendingReports,
                                List<TimelineEntry> currentPeriods,
                                NextPeriod nextSubmission,
                                List<SubmissionLogResponse> todaySubmissions,
                                WhatsAppConfigStatus whatsapp) {

    public record WhatsAppConfigStatus(String provider, boolean configured, String recipientType, String recipient) {
    }
}
