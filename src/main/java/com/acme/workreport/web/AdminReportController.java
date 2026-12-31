package com.acme.workreport.web;

import com.acme.workreport.domain.ReportStatus;
import com.acme.workreport.dto.*;
import com.acme.workreport.service.DashboardService;
import com.acme.workreport.service.ReportService;
import com.acme.workreport.service.WhatsAppLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminReportController {

    private final ReportService reportService;
    private final DashboardService dashboardService;
    private final WhatsAppLogService whatsAppLogService;
    private final com.acme.workreport.service.LiveTrackingService liveTrackingService;

    @GetMapping("/dashboard")
    public DashboardResponse dashboard() {
        return dashboardService.dashboard();
    }

    /** Live board for today; the admin screen polls this every few seconds. */
    @GetMapping("/live")
    public LiveResponse live() {
        return liveTrackingService.today();
    }

    @GetMapping("/reports")
    public PageResponse<ReportResponse> reports(
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long periodId,
            @RequestParam(required = false) ReportStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return reportService.search(employeeId, from, to, periodId, status, page, size);
    }

    @GetMapping("/whatsapp/submissions")
    public List<SubmissionLogResponse> submissions(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return whatsAppLogService.list(from, to);
    }

    @GetMapping("/whatsapp/submissions/{id}/attempts")
    public List<DeliveryAttemptResponse> attempts(@PathVariable Long id) {
        return whatsAppLogService.attempts(id);
    }

    @GetMapping("/whatsapp/submissions/{id}/message")
    public SubmissionMessageResponse message(@PathVariable Long id) {
        return new SubmissionMessageResponse(whatsAppLogService.message(id));
    }

    @PostMapping("/whatsapp/submissions/{id}/retry")
    public SubmissionLogResponse retry(@PathVariable Long id) {
        return whatsAppLogService.retry(id);
    }
}
