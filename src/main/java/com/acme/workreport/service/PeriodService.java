package com.acme.workreport.service;

import com.acme.workreport.dto.PeriodResponse;
import com.acme.workreport.dto.PeriodTimesRequest;

import java.util.List;

public interface PeriodService {
    List<PeriodResponse> updateTimes(PeriodTimesRequest request);
}
