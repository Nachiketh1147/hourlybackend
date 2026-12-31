package com.acme.workreport.unit;

import com.acme.workreport.domain.Employee;
import com.acme.workreport.domain.EmployeeReport;
import com.acme.workreport.domain.ReportStatus;
import com.acme.workreport.domain.ReportingPeriod;
import com.acme.workreport.domain.WhatsAppSettings;
import com.acme.workreport.service.ScheduleService.PeriodWindow;
import com.acme.workreport.whatsapp.ConsolidatedMessageBuilder;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ConsolidatedMessageBuilderTest {

    private final ConsolidatedMessageBuilder builder = new ConsolidatedMessageBuilder();
    private final ZoneId ist = ZoneId.of("Asia/Kolkata");

    private WhatsAppSettings settings() {
        WhatsAppSettings s = new WhatsAppSettings();
        s.setRecipient("917411379828");
        s.setAddressee("@Anagha Ma'am Ma'am");
        s.setTeamName("Java back-End Team");
        return s;
    }

    private PeriodWindow window(LocalDate d, String start, String end, String submit) {
        ReportingPeriod p = new ReportingPeriod();
        p.setId(1L);
        p.setCode("R1");
        p.setName("Report 1");
        p.setWorkStart(LocalTime.parse(start));
        p.setWorkEnd(LocalTime.parse(end));
        p.setSubmissionTime(LocalTime.parse(submit));
        return new PeriodWindow(p, d, ZonedDateTime.of(d, p.getWorkStart(), ist), ZonedDateTime.of(d, p.getSubmissionTime(), ist));
    }

    private EmployeeReport report(String name, String text, ReportStatus status) {
        Employee e = new Employee();
        e.setName(name);
        EmployeeReport r = new EmployeeReport();
        r.setEmployee(e);
        r.setWorkDescription(text);
        r.setStatus(status);
        return r;
    }

    @Test
    void opensWithTheTeamsGreetingFormat() {
        // Thursday, 3 September 2026, report time 9:30 to 11:30
        String msg = builder.build(window(LocalDate.of(2026, 9, 3), "09:30", "11:30", "11:45"), List.of(), List.of(), settings());
        assertThat(msg).startsWith("Hi good morning ma'am\n"
                + "@Anagha Ma'am Ma'am\n"
                + "Java back-End Team Report | Thursday | 3/09/2026 |\n"
                + "Report Time: 9:30 to 11:30");
    }

    @Test
    void greetingFollowsTheTimeOfDayAndTimesUseTwelveHourClock() {
        String afternoon = builder.build(window(LocalDate.of(2026, 9, 3), "14:00", "16:00", "16:15"), List.of(), List.of(), settings());
        assertThat(afternoon).startsWith("Hi good afternoon ma'am").contains("Report Time: 2:00 to 4:00");
        String evening = builder.build(window(LocalDate.of(2026, 9, 3), "16:00", "18:00", "18:10"), List.of(), List.of(), settings());
        assertThat(evening).startsWith("Hi good evening ma'am").contains("Report Time: 4:00 to 6:00");
    }

    @Test
    void listsSubmittedWorkAndNonSubmitters() {
        String msg = builder.build(window(LocalDate.of(2026, 12, 18), "09:30", "11:30", "11:45"),
                List.of(report("Alice", "Fixed bug 12", ReportStatus.SUBMITTED), report("Bob", "Wrote docs\n\n\n\nand tests", ReportStatus.SUBMITTED)),
                List.of(report("Carol", null, ReportStatus.MISSED)), settings());

        assertThat(msg).contains("Submitted: 2 of 3")
                .contains("*1. Alice*\nFixed bug 12")
                .contains("*2. Bob*\nWrote docs\n\nand tests")
                .contains("Not submitted (1)")
                .contains("• Carol");
    }

    @Test
    void saysSoWhenEveryoneSubmitted() {
        String msg = builder.build(window(LocalDate.of(2026, 12, 18), "09:30", "11:30", "11:45"),
                List.of(report("Alice", "x", ReportStatus.SUBMITTED)), List.of(), settings());
        assertThat(msg).contains("Everyone submitted on time.").doesNotContain("Not submitted");
    }

    @Test
    void saysSoWhenNobodySubmitted() {
        String msg = builder.build(window(LocalDate.of(2026, 12, 18), "09:30", "11:30", "11:45"),
                List.of(), List.of(report("Carol", null, ReportStatus.MISSED)), settings());
        assertThat(msg).contains("No reports were submitted for this period.").contains("Submitted: 0 of 1");
    }
}
