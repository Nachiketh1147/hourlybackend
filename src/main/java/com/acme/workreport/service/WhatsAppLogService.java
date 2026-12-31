package com.acme.workreport.service;

import com.acme.workreport.dto.DeliveryAttemptResponse;
import com.acme.workreport.dto.SubmissionLogResponse;

import java.time.LocalDate;
import java.util.List;

public interface WhatsAppLogService {
    List<SubmissionLogResponse> list(LocalDate from, LocalDate to);

    List<DeliveryAttemptResponse> attempts(Long logId);

    /** The exact consolidated message text of a submission, so an admin can copy it. */
    String message(Long logId);

    /** Re-queues a FAILED or EXHAUSTED submission. A SENT submission can never be re-sent. */
    SubmissionLogResponse retry(Long logId);
}
