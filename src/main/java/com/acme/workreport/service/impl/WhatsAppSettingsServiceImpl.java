package com.acme.workreport.service.impl;

import com.acme.workreport.domain.RecipientType;
import com.acme.workreport.domain.WhatsAppSettings;
import com.acme.workreport.dto.WhatsAppSettingsRequest;
import com.acme.workreport.dto.WhatsAppSettingsResponse;
import com.acme.workreport.exception.ApiException;
import com.acme.workreport.repository.WhatsAppSettingsRepository;
import com.acme.workreport.service.WhatsAppSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
@RequiredArgsConstructor
public class WhatsAppSettingsServiceImpl implements WhatsAppSettingsService {

    private static final String DEFAULT_COUNTRY_CODE = "91";

    private final WhatsAppSettingsRepository repository;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public WhatsAppSettings current() {
        return repository.findById(WhatsAppSettings.SINGLETON_ID)
                .orElseThrow(() -> new IllegalStateException("whatsapp_settings row is missing"));
    }

    @Override
    @Transactional(readOnly = true)
    public WhatsAppSettingsResponse get() {
        return toResponse(current());
    }

    @Override
    @Transactional
    public WhatsAppSettingsResponse update(WhatsAppSettingsRequest request) {
        WhatsAppSettings s = current();
        s.setRecipientType(request.recipientType());
        s.setRecipient(normalizeRecipient(request.recipientType(), request.recipient()));
        s.setAddressee(request.addressee().trim());
        s.setTeamName(request.teamName().trim());
        s.setUpdatedAt(clock.instant());
        return toResponse(repository.save(s));
    }

    /** Phone numbers are stored in international format without "+"; a bare 10-digit Indian number gets 91 added. */
    static String normalizeRecipient(RecipientType type, String raw) {
        String value = raw.trim();
        if (type == RecipientType.GROUP) {
            if (value.isEmpty()) {
                throw ApiException.badRequest("INVALID_RECIPIENT", "Enter the WhatsApp group id.");
            }
            return value;
        }
        String digits = value.replaceAll("[\\s+\\-()]", "");
        if (!digits.matches("\\d+")) {
            throw ApiException.badRequest("INVALID_PHONE", "Enter the phone number using digits only.");
        }
        if (digits.length() == 10) {
            digits = DEFAULT_COUNTRY_CODE + digits;
        }
        if (digits.length() < 11 || digits.length() > 15) {
            throw ApiException.badRequest("INVALID_PHONE", "Enter a 10-digit number, or a full number with country code.");
        }
        return digits;
    }

    private WhatsAppSettingsResponse toResponse(WhatsAppSettings s) {
        return new WhatsAppSettingsResponse(s.getRecipientType(), s.getRecipient(), s.getAddressee(), s.getTeamName(), s.getUpdatedAt());
    }
}
