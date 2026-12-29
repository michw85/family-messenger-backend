package com.familymessenger.backend.controller;

import com.familymessenger.backend.entity.User;
import com.familymessenger.backend.repository.UserRepository;
import com.familymessenger.backend.security.JwtTokenProvider;
import com.familymessenger.backend.security.LoginAttemptService;
import com.familymessenger.backend.security.OtpService;
import com.familymessenger.backend.security.PasswordResetService;
import com.familymessenger.backend.security.RateLimiterService;
import com.familymessenger.backend.security.RefreshTokenService;
import com.familymessenger.backend.service.FcmService;
import com.familymessenger.backend.service.UserService;
import com.familymessenger.backend.service.VerificationCodeSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Вход и сброс пароля с настоящим UserService: email с пробелом и заглавными
 * буквами, вход по email, понятная причина отказа и отсутствие паролей в журнале.
 * Login and password reset with the real UserService: emails with spaces and
 * capitals, login by email, a clear rejection reason, and no passwords in the log.
 */
@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(UserService.class)
@ExtendWith(OutputCaptureExtension.class)
class AuthControllerTest {

    private static final String TYPED_EMAIL = " Alice@Example.com ";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;
    @MockitoBean
    private PasswordEncoder passwordEncoder;
    @MockitoBean
    private AuthenticationManager authenticationManager;
    @MockitoBean
    private JwtTokenProvider tokenProvider;
    @MockitoBean
    private LoginAttemptService loginAttemptService;
    @MockitoBean
    private RefreshTokenService refreshTokenService;
    @MockitoBean
    private OtpService otpService;
    @MockitoBean
    private VerificationCodeSender emailService;
    @MockitoBean
    private PasswordResetService passwordResetService;
    @MockitoBean
    private RateLimiterService rateLimiterService;
    @MockitoBean
    private FcmService fcmService;
    @MockitoBean
    private UserDetailsService userDetailsService;

    @BeforeEach
    void setUp() {
        User alice = new User();
        alice.setId(1L);
        alice.setUsername("alice");
        alice.setEmail("alice@example.com");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(rateLimiterService.tryAcquire(anyString(), anyInt(), any())).thenReturn(true);
    }

    private ResultActions postJson(String path, String json) throws Exception {
        return mockMvc.perform(post("/api/auth" + path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void loginByEmailSendsTheCode() throws Exception {
        when(otpService.generateAndStore("alice")).thenReturn("111222");

        postJson("/login", "{\"username\":\"" + TYPED_EMAIL + "\",\"password\":\"Passw0rd1\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.otpRequired").value(true));

        verify(authenticationManager).authenticate(argThat(a -> "alice".equals(a.getName())));
        verify(emailService).sendOtpEmail("alice@example.com", "111222");
    }

    @Test
    void noEmailIsSentForTheAccountWithAFixedCode() throws Exception {
        when(otpService.usesFixedCode("alice")).thenReturn(true);

        postJson("/login", "{\"username\":\"alice\",\"password\":\"Passw0rd1\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.otpRequired").value(true));

        verify(otpService).generateAndStore("alice");
        verify(emailService, never()).sendOtpEmail(anyString(), any());
    }

    @Test
    void theCodeIsAcceptedWhenTheAppSendsTheEmailAsUsername() throws Exception {
        when(otpService.verify("alice", "111222")).thenReturn(true);
        when(tokenProvider.generateToken("alice")).thenReturn("jwt");

        postJson("/login/verify-otp", "{\"username\":\"" + TYPED_EMAIL + "\",\"code\":\"111222\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.username").value("alice"));
    }

    @Test
    void forgotPasswordIgnoresSpacesAndCase() throws Exception {
        when(passwordResetService.generateAndStore("alice@example.com")).thenReturn("333444");

        postJson("/forgot-password", "{\"email\":\"" + TYPED_EMAIL + "\"}").andExpect(status().isOk());

        verify(emailService).sendPasswordResetEmail("alice@example.com", "333444");
    }

    @Test
    void resetPasswordIgnoresSpacesAndCaseInTheEmail() throws Exception {
        when(passwordResetService.verify("alice@example.com", "333444")).thenReturn(true);

        postJson("/reset-password", "{\"email\":\"" + TYPED_EMAIL + "\",\"code\":\"333444\",\"newPassword\":\"Passw0rd1\"}")
                .andExpect(status().isOk());
    }

    @Test
    void aWeakPasswordIsExplainedAndNeverLogged(CapturedOutput output) throws Exception {
        postJson("/reset-password", "{\"email\":\"alice@example.com\",\"code\":\"333444\",\"newPassword\":\"weak77\"}")
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("at least 8 characters")))
                .andExpect(content().string(containsString("uppercase letter")));

        assertFalse(output.getAll().contains("weak77"));
    }
}
