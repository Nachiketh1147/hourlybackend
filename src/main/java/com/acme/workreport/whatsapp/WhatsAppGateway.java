package com.acme.workreport.whatsapp;

import com.acme.workreport.domain.RecipientType;

/** Port to the messaging provider. Implementations must never report success unless delivery was confirmed. */
public interface WhatsAppGateway {

    SendResult send(RecipientType type, String to, String text);
}
