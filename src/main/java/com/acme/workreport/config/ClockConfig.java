package com.acme.workreport.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class ClockConfig {
    /** Single source of "now" for all business rules; overridden in tests. */
    @Bean
    public Clock clock(AppProperties props) {
        return Clock.system(props.zone());
    }
}
