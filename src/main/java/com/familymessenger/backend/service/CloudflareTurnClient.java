package com.familymessenger.backend.service;

import com.familymessenger.backend.dto.TurnCredentialsDto;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Cloudflare Realtime TURN - управляемая замена coturn для хостингов без
 * широкого диапазона UDP-портов. Временные доступы выдаёт API Cloudflare;
 * имя пользователя Bonds туда не передаётся.
 * Cloudflare Realtime TURN - a managed replacement for coturn on hosts without
 * a wide UDP port range. Short-lived credentials come from Cloudflare's API;
 * the Bonds username is never sent there.
 */
@Component
public class CloudflareTurnClient {

    private static final String BASE_URL = "https://rtc.live.cloudflare.com";

    private final String keyId;
    private final String apiToken;
    private final RestClient restClient;

    @Autowired
    public CloudflareTurnClient(@Value("${turn.cloudflare.key-id:}") String keyId,
                                @Value("${turn.cloudflare.api-token:}") String apiToken) {
        this(keyId, apiToken, defaultBuilder());
    }

    CloudflareTurnClient(String keyId, String apiToken, RestClient.Builder builder) {
        this.keyId = keyId;
        this.apiToken = apiToken;
        this.restClient = builder.baseUrl(BASE_URL).build();
    }

    private static RestClient.Builder defaultBuilder() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(5000);
        return RestClient.builder().requestFactory(factory);
    }

    public boolean isEnabled() {
        return !keyId.isBlank() && !apiToken.isBlank();
    }

    public TurnCredentialsDto generate(long ttlSeconds) {
        JsonNode response = restClient.post()
                .uri("/v1/turn/keys/{keyId}/credentials/generate-ice-servers", keyId)
                .header("Authorization", "Bearer " + apiToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("ttl", ttlSeconds))
                .retrieve()
                .body(JsonNode.class);

        // Сводим список серверов к прежнему формату ответа, чтобы не менять
        // мобильное приложение: все адреса + одна пара username/credential
        // Flatten the server list to the existing response format so the mobile
        // app needs no change: all URLs + a single username/credential pair
        List<String> urls = new ArrayList<>();
        String username = null;
        String credential = null;
        if (response != null) {
            for (JsonNode server : response.path("iceServers")) {
                for (JsonNode url : server.path("urls")) {
                    urls.add(url.asText());
                }
                if (server.hasNonNull("username") && server.hasNonNull("credential")) {
                    username = server.get("username").asText();
                    credential = server.get("credential").asText();
                }
            }
        }
        if (urls.isEmpty() || username == null) {
            throw new IllegalStateException("Cloudflare TURN returned no usable credentials");
        }

        return TurnCredentialsDto.builder()
                .username(username)
                .credential(credential)
                .ttlSeconds(ttlSeconds)
                .urls(urls)
                .build();
    }
}
