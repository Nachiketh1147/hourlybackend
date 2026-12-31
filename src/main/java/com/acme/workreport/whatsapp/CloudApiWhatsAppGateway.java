package com.acme.workreport.whatsapp;

import com.acme.workreport.config.AppProperties;
import com.acme.workreport.domain.RecipientType;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;

/**
 * WhatsApp Business Platform (Cloud API) text messages.
 * POST {base}/{version}/{phone-number-id}/messages with recipient_type=individual (to=<phone, digits only>)
 * or recipient_type=group (to=<group id>; the group must have been created through the Groups API).
 * Free-form text to a phone is only accepted by WhatsApp inside the 24-hour customer-service window.
 */
@Slf4j
public class CloudApiWhatsAppGateway implements WhatsAppGateway {

    private static final int MAX_ERROR_LENGTH = 500;

    private final RestClient restClient;
    private final AppProperties.Whatsapp config;

    public CloudApiWhatsAppGateway(RestClient restClient, AppProperties.Whatsapp config) {
        this.restClient = restClient;
        this.config = config;
    }

    @Override
    public SendResult send(RecipientType type, String to, String text) {
        Map<String, Object> body = Map.of(
                "messaging_product", "whatsapp",
                "recipient_type", type == RecipientType.GROUP ? "group" : "individual",
                "to", to,
                "type", "text",
                "text", Map.of("preview_url", false, "body", text));
        try {
            ResponseEntity<JsonNode> response = restClient.post()
                    .uri("/{version}/{phoneNumberId}/messages", config.getApiVersion(), config.getPhoneNumberId())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + config.getAccessToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toEntity(JsonNode.class);

            int status = response.getStatusCode().value();
            JsonNode json = response.getBody();
            String messageId = json == null ? null : json.path("messages").path(0).path("id").asText(null);
            if (messageId == null || messageId.isBlank()) {
                return SendResult.failure(status, "WhatsApp responded " + status + " without a message id; not treating as delivered.");
            }
            return SendResult.accepted(messageId, status);
        } catch (RestClientResponseException e) {
            return SendResult.failure(e.getStatusCode().value(),
                    "HTTP " + e.getStatusCode().value() + ": " + truncate(e.getResponseBodyAsString()));
        } catch (RestClientException e) {
            return SendResult.failure(null, "Network error: " + truncate(String.valueOf(e.getMessage())));
        }
    }

    private static String truncate(String s) {
        if (s == null) {
            return "";
        }
        String cleaned = s.replaceAll("\\s+", " ").trim();
        return cleaned.length() <= MAX_ERROR_LENGTH ? cleaned : cleaned.substring(0, MAX_ERROR_LENGTH) + "…";
    }
}
