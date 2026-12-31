package com.acme.workreport.repository;

import com.acme.workreport.domain.WhatsAppSettings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WhatsAppSettingsRepository extends JpaRepository<WhatsAppSettings, Short> {
}
