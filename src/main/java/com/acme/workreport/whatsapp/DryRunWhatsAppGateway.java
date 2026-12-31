package com.acme.workreport.whatsapp;

import com.acme.workreport.domain.RecipientType;
import lombok.extern.slf4j.Slf4j;

/** Development gateway: logs the message and reports a dry run. It is never recorded as SENT. */
@Slf4j
public class DryRunWhatsAppGateway implements WhatsAppGateway {

    @Override
    public SendResult send(RecipientType type, String to, String text) {
        log.info("[WHATSAPP DRY RUN] would send {} characters to {} '{}':\n{}", text.length(), type, to, text);
        return SendResult.dryRun();
    }
}
