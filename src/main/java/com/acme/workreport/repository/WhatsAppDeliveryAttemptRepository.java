package com.acme.workreport.repository;

import com.acme.workreport.domain.WhatsAppDeliveryAttempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WhatsAppDeliveryAttemptRepository extends JpaRepository<WhatsAppDeliveryAttempt, Long> {
    List<WhatsAppDeliveryAttempt> findBySubmissionLogIdOrderByIdAsc(Long submissionLogId);
}
