package com.familymessenger.backend.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;

/**
 * Одноразовые коды подтверждения входа (2FA по email), хранятся в Redis с TTL.
 * One-time login verification codes (email 2FA), stored in Redis with a TTL.
 */
@Slf4j
@Service
public class OtpService {

    private static final Duration OTP_TTL = Duration.ofMinutes(15);
    private static final String KEY_PREFIX = "login:otp:";

    private final StringRedisTemplate redisTemplate;
    private final SecureRandom secureRandom = new SecureRandom();
    private final String reviewUsername;
    private final String reviewCode;

    public OtpService(StringRedisTemplate redisTemplate,
                      @Value("${review.login.username:googlereview}") String reviewUsername,
                      @Value("${review.login.code:}") String reviewCode) {
        this.redisTemplate = redisTemplate;
        this.reviewUsername = reviewUsername;
        this.reviewCode = reviewCode.trim();
        if (!this.reviewCode.isEmpty() && !this.reviewCode.matches("\\d{6}")) {
            log.warn("REVIEW_LOGIN_CODE is ignored: it must be exactly 6 digits");
        }
    }

    /**
     * Аккаунт проверяющих Google Play: они не могут прочитать письмо, поэтому
     * код для него постоянный (REVIEW_LOGIN_CODE). Пока код не задан, это обычный аккаунт.
     * The Google Play reviewers' account: they cannot read the email, so its code
     * is fixed (REVIEW_LOGIN_CODE). While no code is set, it is an ordinary account.
     */
    public boolean usesFixedCode(String username) {
        return reviewCode.matches("\\d{6}") && reviewUsername.equals(username);
    }

    private String key(String username) {
        return KEY_PREFIX + username.toLowerCase();
    }

    /**
     * Генерирует новый 6-значный код, сохраняет его в Redis и возвращает.
     * Постоянный код тоже сохраняется только здесь, то есть после верного пароля.
     * Generates a new 6-digit code, stores it in Redis and returns it.
     * The fixed code is also stored only here, i.e. after a correct password.
     */
    public String generateAndStore(String username) {
        String code = usesFixedCode(username)
                ? reviewCode
                : String.format("%06d", secureRandom.nextInt(1_000_000));
        redisTemplate.opsForValue().set(key(username), code, OTP_TTL);
        return code;
    }

    /**
     * Проверяет код; при совпадении сразу удаляет его (одноразовый)
     * Verifies the code; deletes it immediately on match (single use)
     */
    public boolean verify(String username, String code) {
        if (code == null) {
            return false;
        }
        String stored = redisTemplate.opsForValue().get(key(username));
        boolean matches = stored != null && stored.equals(code.trim());
        if (matches) {
            redisTemplate.delete(key(username));
        }
        return matches;
    }
}
