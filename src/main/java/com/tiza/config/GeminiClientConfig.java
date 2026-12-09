package com.tiza.config;

import java.net.http.HttpClient;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import com.tiza.ai.GeminiClient;

/**
 * Construye el {@link GeminiClient} sobre el {@link RestClient.Builder} autoconfigurado
 * por Spring Boot (que ya trae el ObjectMapper de la aplicación), añadiendo timeouts.
 */
@Configuration
public class GeminiClientConfig {

    @Bean
    public GeminiClient geminiClient(RestClient.Builder restClientBuilder, GeminiProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.connectTimeout())
                .build();

        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());

        return new GeminiClient(restClientBuilder.requestFactory(requestFactory), properties);
    }
}
