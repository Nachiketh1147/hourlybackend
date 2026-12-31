package com.acme.workreport.service;

/** Closes finished reporting periods and delivers the consolidated WhatsApp message. Safe to call repeatedly. */
public interface PeriodProcessingService {

    /** Creates missing snapshots for every closed period (including catch-up after downtime) and delivers/retries pending ones. */
    void processDue();
}
