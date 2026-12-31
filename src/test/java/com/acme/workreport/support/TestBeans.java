package com.acme.workreport.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.ZonedDateTime;

@TestConfiguration
public class TestBeans {

    @Bean
    @Primary
    public MutableClock testClock() {
        return new MutableClock(ZonedDateTime.of(2026, 12, 18, 9, 35, 0, 0, MutableClock.IST).toInstant(), MutableClock.IST);
    }

    @Bean
    @Primary
    public FakeWhatsAppGateway fakeWhatsAppGateway() {
        return new FakeWhatsAppGateway();
    }
}
