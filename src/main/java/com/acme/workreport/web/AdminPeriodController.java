package com.acme.workreport.web;

import com.acme.workreport.dto.PeriodResponse;
import com.acme.workreport.dto.PeriodTimesRequest;
import com.acme.workreport.service.PeriodService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/periods")
@RequiredArgsConstructor
public class AdminPeriodController {

    private final PeriodService periodService;

    @PutMapping
    public List<PeriodResponse> update(@Valid @RequestBody PeriodTimesRequest request) {
        return periodService.updateTimes(request);
    }
}
