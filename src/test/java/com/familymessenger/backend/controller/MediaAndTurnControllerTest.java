package com.familymessenger.backend.controller;

import com.familymessenger.backend.entity.User;
import com.familymessenger.backend.security.JwtTokenProvider;
import com.familymessenger.backend.security.SecurityConfig;
import com.familymessenger.backend.service.ChatService;
import com.familymessenger.backend.service.FcmService;
import com.familymessenger.backend.service.FileService;
import com.familymessenger.backend.service.TurnCredentialService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({MediaController.class, CallRestController.class})
@Import(SecurityConfig.class)
@TestPropertySource(properties = "app.cors.allowed-origins=http://localhost:19006")
class MediaAndTurnControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FileService fileService;
    @MockitoBean
    private TurnCredentialService turnCredentialService;
    @MockitoBean
    private ChatService chatService;
    @MockitoBean
    private FcmService fcmService;
    @MockitoBean
    private SimpMessagingTemplate messagingTemplate;
    @MockitoBean
    private JwtTokenProvider jwtTokenProvider;
    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void mediaRedirectsToASignedLinkWithoutAToken() throws Exception {
        when(fileService.presignedUrl("images/7_a.jpg")).thenReturn("https://r2.example/b/images/7_a.jpg?sig=1");

        mockMvc.perform(get("/media/images/7_a.jpg"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://r2.example/b/images/7_a.jpg?sig=1"));
    }

    @Test
    void turnFailureIsReportedAs503NotAsAnExpiredToken() throws Exception {
        User alice = new User();
        alice.setId(1L);
        alice.setUsername("alice");
        when(turnCredentialService.generate("alice")).thenThrow(new IllegalStateException("down"));

        mockMvc.perform(get("/api/calls/turn-credentials").with(user(alice)))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void turnCredentialsStillRequireAToken() throws Exception {
        mockMvc.perform(get("/api/calls/turn-credentials")).andExpect(status().isUnauthorized());
    }
}
