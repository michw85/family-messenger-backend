package com.familymessenger.backend.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * Только для локальной разработки: вместо письма код печатается в консоль
 * backend, чтобы входить без Gmail-ключей. Профиль local никогда не деплоится.
 * Local development only: instead of an email the code is printed to the
 * backend console, so you can log in without Gmail credentials. The local
 * profile is never deployed.
 */
@Slf4j
@Service
@Profile("local")
public class ConsoleCodeSender implements VerificationCodeSender {

    @Override
    public void sendOtpEmail(String to, String code) {
        log.warn("\n\n    >>> [DEV] OTP-код входа для {}: {}\n", to, code);
    }

    @Override
    public void sendPasswordResetEmail(String to, String code) {
        log.warn("\n\n    >>> [DEV] Код сброса пароля для {}: {}\n", to, code);
    }
}
