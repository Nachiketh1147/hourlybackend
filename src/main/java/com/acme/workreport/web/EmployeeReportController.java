package com.acme.workreport.web;

import com.acme.workreport.domain.ReportStatus;
import com.acme.workreport.dto.PageResponse;
import com.acme.workreport.dto.ReportResponse;
import com.acme.workreport.dto.SubmitReportRequest;
import com.acme.workreport.dto.WorkspaceResponse;
import com.acme.workreport.security.CurrentUserService;
import com.acme.workreport.service.ReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/** Employee-only. The employee is always derived from the authenticated token, never from request parameters. */
@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class EmployeeReportController {

    private final ReportService reportService;
    private final CurrentUserService currentUser;

    @GetMapping("/workspace")
    public WorkspaceResponse workspace(Authentication auth) {
        return reportService.workspace(currentUser.requireEmployee(auth));
    }

    @PostMapping
    public ReportResponse submit(Authentication auth, @Valid @RequestBody SubmitReportRequest request) {
        return reportService.submit(currentUser.requireEmployee(auth), request);
    }

    @GetMapping("/history")
    public PageResponse<ReportResponse> history(
            Authentication auth,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long periodId,
            @RequestParam(required = false) ReportStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return reportService.history(currentUser.requireEmployee(auth), from, to, periodId, status, page, size);
    }
}
