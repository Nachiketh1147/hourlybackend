package com.acme.workreport.unit;

import com.acme.workreport.config.AppProperties;
import com.acme.workreport.domain.RecipientType;
import com.acme.workreport.whatsapp.CloudApiWhatsAppGateway;
import com.acme.workreport.whatsapp.SendResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CloudApiWhatsAppGatewayTest {

    private MockRestServiceServer server;
    private CloudApiWhatsAppGateway gateway;

    @BeforeEach
    void setUp() {
        AppProperties.Whatsapp cfg = new AppProperties.Whatsapp();
        cfg.setApiVersion("v27.0");
        cfg.setPhoneNumberId("12345");
        cfg.setAccessToken("secret-token");
        RestClient.Builder builder = RestClient.builder().baseUrl("https://graph.example.test");
        server = MockRestServiceServer.bindTo(builder).build();
        gateway = new CloudApiWhatsAppGateway(builder.build(), cfg);
    }

    @Test
    void sendsGroupTextMessageAndReturnsMessageIdOnlyWhenWhatsAppConfirms() {
        server.expect(requestTo("https://graph.example.test/v27.0/12345/messages"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer secret-token"))
                .andExpect(jsonPath("$.messaging_product").value("whatsapp"))
                .andExpect(jsonPath("$.recipient_type").value("group"))
                .andExpect(jsonPath("$.to").value("GROUP123"))
                .andExpect(jsonPath("$.type").value("text"))
                .andExpect(jsonPath("$.text.body").value("hello team"))
                .andRespond(withSuccess("{\"messaging_product\":\"whatsapp\",\"messages\":[{\"id\":\"wamid.ABC\"}]}", MediaType.APPLICATION_JSON));

        SendResult result = gateway.send(RecipientType.GROUP, "GROUP123", "hello team");

        assertThat(result.success()).isTrue();
        assertThat(result.messageId()).isEqualTo("wamid.ABC");
        server.verify();
    }

    @Test
    void sendsToAPhoneNumberAsAnIndividualRecipient() {
        server.expect(requestTo("https://graph.example.test/v27.0/12345/messages"))
                .andExpect(jsonPath("$.recipient_type").value("individual"))
                .andExpect(jsonPath("$.to").value("917411379828"))
                .andRespond(withSuccess("{\"messages\":[{\"id\":\"wamid.PHONE\"}]}", MediaType.APPLICATION_JSON));

        SendResult result = gateway.send(RecipientType.PHONE, "917411379828", "hello");

        assertThat(result.success()).isTrue();
        assertThat(result.messageId()).isEqualTo("wamid.PHONE");
        server.verify();
    }

    @Test
    void successResponseWithoutMessageIdIsNotTreatedAsDelivered() {
        server.expect(requestTo("https://graph.example.test/v27.0/12345/messages"))
                .andRespond(withSuccess("{\"messaging_product\":\"whatsapp\"}", MediaType.APPLICATION_JSON));
        SendResult result = gateway.send(RecipientType.GROUP, "G", "x");
        assertThat(result.success()).isFalse();
        assertThat(result.error()).contains("without a message id");
    }

    @Test
    void httpErrorsBecomeFailuresWithStatusAndBody_andNeverLeakTheToken() {
        server.expect(requestTo("https://graph.example.test/v27.0/12345/messages"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"Recipient not in group\",\"code\":131009}}"));
        SendResult result = gateway.send(RecipientType.GROUP, "G", "x");
        assertThat(result.success()).isFalse();
        assertThat(result.httpStatus()).isEqualTo(400);
        assertThat(result.error()).contains("131009").doesNotContain("secret-token");
    }

    @Test
    void serverErrorsAreFailures() {
        server.expect(requestTo("https://graph.example.test/v27.0/12345/messages"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        SendResult result = gateway.send(RecipientType.GROUP, "G", "x");
        assertThat(result.success()).isFalse();
        assertThat(result.httpStatus()).isEqualTo(503);
    }
}
