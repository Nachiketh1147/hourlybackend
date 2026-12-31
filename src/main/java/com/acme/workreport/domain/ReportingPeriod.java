package com.acme.workreport.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalTime;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "reporting_periods")
public class ReportingPeriod {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 10)
    private String code;

    @Column(nullable = false, length = 60)
    private String name;

    /** Reports are accepted from this time... */
    @Column(name = "work_start", nullable = false)
    private LocalTime workStart;

    /** End of the work period being reported on (informational). */
    @Column(name = "work_end", nullable = false)
    private LocalTime workEnd;

    /** ...until this time (exclusive). This is both the deadline and the automatic WhatsApp submission time. */
    @Column(name = "submission_time", nullable = false)
    private LocalTime submissionTime;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
}
