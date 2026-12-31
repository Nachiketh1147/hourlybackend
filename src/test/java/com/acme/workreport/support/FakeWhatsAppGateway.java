package com.acme.workreport.support;

import com.acme.workreport.domain.RecipientType;
import com.acme.workreport.whatsapp.SendResult;
import com.acme.workreport.whatsapp.WhatsAppGateway;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

public class FakeWhatsAppGateway implements WhatsAppGateway {

    public final List<String> sent = new CopyOnWriteArrayList<>();
    public final AtomicInteger failuresRemaining = new AtomicInteger();
    public volatile boolean alwaysFail;
    public volatile String lastTo;
    public volatile RecipientType lastType;

    @Override
    public SendResult send(RecipientType type, String to, String text) {
        if (alwaysFail || failuresRemaining.getAndUpdate(n -> n > 0 ? n - 1 : 0) > 0) {
            return SendResult.failure(500, "simulated WhatsApp outage");
        }
        lastTo = to;
        lastType = type;
        sent.add(text);
        return SendResult.accepted("wamid.TEST" + sent.size(), 200);
    }

    public void reset() {
        sent.clear();
        failuresRemaining.set(0);
        alwaysFail = false;
    }
}
