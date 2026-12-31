package com.acme.workreport.service;

import com.acme.workreport.domain.Employee;
import com.acme.workreport.domain.ReportStatus;
import com.acme.workreport.dto.PageResponse;
import com.acme.workreport.dto.PeriodResponse;
import com.acme.workreport.dto.ReportResponse;
import com.acme.workreport.dto.SubmitReportRequest;
import com.acme.workreport.dto.WorkspaceResponse;

import java.time.LocalDate;
import java.util.List;

public interface ReportService {

    List<PeriodResponse> periods();

    WorkspaceResponse workspace(Employee employee);

    ReportResponse submit(Employee employee, SubmitReportRequest request);

    PageResponse<ReportResponse> history(Employee employee, LocalDate from, LocalDate to, Long periodId, ReportStatus status, int page, int size);

    PageResponse<ReportResponse> search(Long employeeId, LocalDate from, LocalDate to, Long periodId, ReportStatus status, int page, int size);
}
