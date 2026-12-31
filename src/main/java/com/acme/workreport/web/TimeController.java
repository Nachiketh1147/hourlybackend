package com.acme.workreport.web;

import com.acme.workreport.service.ScheduleService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/** The server's clock, so every screen shows the same live date and time regardless of the device's own clock. */
@RestController
@RequestMapping("/api/time")
@RequiredArgsConstructor
public class TimeController {

    public record ServerTime(Instant serverTime, String timezone) {
    }

    private final ScheduleService schedule;

    @GetMapping
    public ServerTime now() {
        return new ServerTime(schedule.now(), schedule.zone().getId());
    }
}
