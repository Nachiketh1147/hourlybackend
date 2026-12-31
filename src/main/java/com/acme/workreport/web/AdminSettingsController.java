package com.acme.workreport.web;

import com.acme.workreport.dto.WhatsAppSettingsRequest;
import com.acme.workreport.dto.WhatsAppSettingsResponse;
import com.acme.workreport.service.WhatsAppSettingsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/settings/whatsapp")
@RequiredArgsConstructor
public class AdminSettingsController {

    private final WhatsAppSettingsService settings;

    @GetMapping
    public WhatsAppSettingsResponse get() {
        return settings.get();
    }

    @PutMapping
    public WhatsAppSettingsResponse update(@Valid @RequestBody WhatsAppSettingsRequest request) {
        return settings.update(request);
    }
}
