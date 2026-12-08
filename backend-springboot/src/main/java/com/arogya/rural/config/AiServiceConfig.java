package com.arogya.rural.config;

import com.arogya.rural.service.AiCallMonitor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties({AiServiceProperties.class, AiLimitsProperties.class, InsightsProperties.class})
public class AiServiceConfig {

    public static final String SERVICE_KEY_HEADER = "X-AI-Service-Key";

    /** Client without call logging; the application uses the bean below. */
    public RestClient aiRestClient(AiServiceProperties properties) {
        return aiRestClient(properties, null);
    }

    @Bean
    public RestClient aiRestClient(AiServiceProperties properties, AiCallMonitor monitor) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.getConnectTimeout());
        requestFactory.setReadTimeout(properties.getReadTimeout());

        RestClient.Builder builder = RestClient.builder()
                .baseUrl(properties.getBaseUrl())
                .requestFactory(requestFactory);
        if (monitor != null) {
            builder.requestInterceptor(monitor);
        }
        String sharedSecret = properties.getSharedSecret();
        if (sharedSecret != null && !sharedSecret.isBlank()) {
            builder.defaultHeader(SERVICE_KEY_HEADER, sharedSecret.trim());
        }
        return builder.build();
    }
}
