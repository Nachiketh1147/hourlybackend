package com.acme.workreport.config;

import com.acme.workreport.whatsapp.CloudApiWhatsAppGateway;
import com.acme.workreport.whatsapp.DryRunWhatsAppGateway;
import com.acme.workreport.whatsapp.WhatsAppGateway;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class WhatsAppConfig {

    @Bean
    @ConditionalOnProperty(name = "app.whatsapp.provider", havingValue = "CLOUD_API")
    public WhatsAppGateway cloudApiGateway(AppProperties props) {
        AppProperties.Whatsapp w = props.getWhatsapp();
        if (blank(w.getPhoneNumberId()) || blank(w.getAccessToken())) {
            throw new IllegalStateException(
                    "WHATSAPP_PROVIDER=CLOUD_API requires WHATSAPP_PHONE_NUMBER_ID and WHATSAPP_ACCESS_TOKEN.");
        }
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(w.getConnectTimeoutMs());
        factory.setReadTimeout(w.getReadTimeoutMs());
        RestClient client = RestClient.builder().baseUrl(w.getApiBaseUrl()).requestFactory(factory).build();
        return new CloudApiWhatsAppGateway(client, w);
    }

    @Bean
    @ConditionalOnProperty(name = "app.whatsapp.provider", havingValue = "DRY_RUN", matchIfMissing = true)
    public WhatsAppGateway dryRunGateway() {
        return new DryRunWhatsAppGateway();
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
