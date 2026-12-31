package com.acme.workreport.whatsapp;

import com.acme.workreport.domain.EmployeeReport;
import com.acme.workreport.domain.WhatsAppSettings;
import com.acme.workreport.service.ScheduleService.PeriodWindow;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Builds the consolidated report. The opening lines follow the format the team uses:
 * <pre>
 * Hi good morning ma'am
 * @Anagha Ma'am Ma'am
 * Java back-End Team Report | Thursday | 3/09/2026 |
 * Report Time: 9:30 to 11:30
 * </pre>
 */
@Component
public class ConsolidatedMessageBuilder {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d/MM/yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm", Locale.ENGLISH);

    public String build(PeriodWindow window, List<EmployeeReport> submitted, List<EmployeeReport> missed, WhatsAppSettings settings) {
        int total = submitted.size() + missed.size();
        List<String> blocks = new ArrayList<>();

        int hour = window.closesAt().getHour();
        String part = hour < 12 ? "morning" : hour < 17 ? "afternoon" : "evening";
        blocks.add("Hi good " + part + " ma'am\n"
                + settings.getAddressee() + "\n"
                + settings.getTeamName() + " Report | " + window.date().format(DAY) + " | " + window.date().format(DATE) + " |\n"
                + "Report Time: " + window.period().getWorkStart().format(TIME) + " to " + window.period().getWorkEnd().format(TIME));

        blocks.add("Submitted: " + submitted.size() + " of " + total);

        if (submitted.isEmpty()) {
            blocks.add("No reports were submitted for this period.");
        }
        int n = 1;
        for (EmployeeReport r : submitted) {
            blocks.add("*" + n++ + ". " + r.getEmployee().getName() + "*\n" + clean(r.getWorkDescription()));
        }

        if (missed.isEmpty()) {
            blocks.add("Everyone submitted on time.");
        } else {
            StringBuilder sb = new StringBuilder("*Not submitted (" + missed.size() + ")*");
            for (EmployeeReport r : missed) {
                sb.append("\n• ").append(r.getEmployee().getName());
            }
            blocks.add(sb.toString());
        }
        return String.join("\n\n", blocks);
    }

    private static String clean(String text) {
        return text == null ? "" : text.strip().replaceAll("\r\n?", "\n").replaceAll("\n{3,}", "\n\n");
    }
}
