package com.acme.workreport.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    @NotBlank
    private String timezone = "Asia/Kolkata";
    private final Schedule schedule = new Schedule();
    private final Security security = new Security();
    private final Bootstrap bootstrap = new Bootstrap();
    private final Cors cors = new Cors();
    private final Whatsapp whatsapp = new Whatsapp();

    public ZoneId zone() {
        return ZoneId.of(timezone);
    }

    @Getter
    @Setter
    public static class Schedule {
        private Set<DayOfWeek> workingDays = EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY);
        private List<LocalDate> holidays = new ArrayList<>();
        @Min(1000)
        private long pollIntervalMs = 15000;
        private long initialDelayMs = 5000;
        /** Grace after a deadline before processing, so in-flight submissions committed before the deadline are included. */
        @Min(0)
        private int processingDelaySeconds = 5;
        /** How many previous days are re-checked on every tick, so downtime never loses a submission. */
        @Min(0)
        private int catchUpDays = 3;
        /** How many days of report history (today included) can be viewed. */
        @Min(1)
        private int historyDays = 7;
    }

    @Getter
    @Setter
    public static class Security {
        private String jwtSecret = "";
        @Min(5)
        private long jwtTtlMinutes = 480;
        @Min(1)
        private int maxFailedLogins = 5;
        @Min(1)
        private int lockoutMinutes = 15;
        /** Initial password for every new or reset employee account. */
        @NotBlank
        private String defaultEmployeePassword = "12345678";
        /** When true, an employee must choose their own password at first sign-in. */
        private boolean forcePasswordChange = true;
    }

    @Getter
    @Setter
    public static class Bootstrap {
        private String adminEmail = "";
        private String adminPassword = "";
    }

    @Getter
    @Setter
    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>();
    }

    @Getter
    @Setter
    public static class Whatsapp {
        /** DRY_RUN never contacts WhatsApp and never records SENT. CLOUD_API uses the WhatsApp Business Platform Groups API. */
        @Pattern(regexp = "DRY_RUN|CLOUD_API", message = "must be DRY_RUN or CLOUD_API")
        private String provider = "DRY_RUN";
        private String apiBaseUrl = "https://graph.facebook.com";
        private String apiVersion = "v27.0";
        private String phoneNumberId = "";
        private String accessToken = "";
        @Min(1)
        private int maxAttempts = 6;
        @Min(1)
        private int initialBackoffSeconds = 60;
        @Min(1)
        private int maxBackoffSeconds = 1800;
        @Min(200)
        private int maxChunkLength = 3800;
        @Min(30)
        private int lockSeconds = 300;
        private int connectTimeoutMs = 5000;
        private int readTimeoutMs = 15000;
    }
}
