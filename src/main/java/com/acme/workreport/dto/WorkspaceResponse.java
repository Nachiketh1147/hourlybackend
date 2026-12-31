package com.acme.workreport.dto;

import java.time.Instant;
import java.util.List;

/**
 * The employee's active workspace: only periods that are open right now carry an editable report.
 * Closed periods appear on the timeline (status only) and are never editable.
 */
public record WorkspaceResponse(Instant serverTime,
                                String timezone,
                                boolean workingDay,
                                List<TimelineEntry> timeline,
                                List<TimelineEntry> openPeriods,
                                NextPeriod nextPeriod) {
}
