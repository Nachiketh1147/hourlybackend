package com.acme.workreport.web;

import com.acme.workreport.dto.PeriodResponse;
import com.acme.workreport.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/periods")
@RequiredArgsConstructor
public class PeriodController {

    private final ReportService reportService;

    @GetMapping
    public List<PeriodResponse> periods() {
        return reportService.periods();
    }
}
