package com.acme.workreport.service;

import com.acme.workreport.domain.WhatsAppSettings;
import com.acme.workreport.dto.WhatsAppSettingsRequest;
import com.acme.workreport.dto.WhatsAppSettingsResponse;

public interface WhatsAppSettingsService {
    WhatsAppSettings current();

    WhatsAppSettingsResponse get();

    WhatsAppSettingsResponse update(WhatsAppSettingsRequest request);
}
