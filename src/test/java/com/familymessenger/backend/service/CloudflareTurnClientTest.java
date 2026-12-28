package com.familymessenger.backend.service;

import com.familymessenger.backend.dto.TurnCredentialsDto;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class CloudflareTurnClientTest {

    private static final String URL =
            "https://rtc.live.cloudflare.com/v1/turn/keys/key1/credentials/generate-ice-servers";

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final CloudflareTurnClient client = new CloudflareTurnClient("key1", "token1", builder);

    @Test
    void isDisabledWithoutAKey() {
        assertFalse(new CloudflareTurnClient("", "").isEnabled());
        assertTrue(client.isEnabled());
    }

    @Test
    void flattensIceServersIntoTheExistingDto() {
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer token1"))
                .andExpect(content().json("{\"ttl\":3600}"))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body("""
                        {"iceServers":[
                          {"urls":["stun:stun.cloudflare.com:3478"]},
                          {"urls":["turn:turn.cloudflare.com:3478?transport=udp","turns:turn.cloudflare.com:443?transport=tcp"],
                           "username":"u","credential":"c"}]}"""));

        TurnCredentialsDto dto = client.generate(3600);

        assertEquals("u", dto.getUsername());
        assertEquals("c", dto.getCredential());
        assertEquals(3600, dto.getTtlSeconds());
        assertEquals(List.of("stun:stun.cloudflare.com:3478",
                "turn:turn.cloudflare.com:3478?transport=udp",
                "turns:turn.cloudflare.com:443?transport=tcp"), dto.getUrls());
        server.verify();
    }

    @Test
    void failsWhenCloudflareRejectsTheToken() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        assertThrows(RestClientException.class, () -> client.generate(3600));
    }

    @Test
    void failsOnAnEmptyResponse() {
        server.expect(requestTo(URL)).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        assertThrows(IllegalStateException.class, () -> client.generate(3600));
    }
}
