package com.familymessenger.backend.service;

/**
 * Доставка одноразовых кодов (вход 2FA, сброс пароля) пользователю.
 * На сервере - {@link EmailService} (Gmail API), в профиле local -
 * {@link ConsoleCodeSender} (код просто печатается в лог).
 * Delivers one-time codes (2FA login, password reset) to the user.
 * On the server - {@link EmailService} (Gmail API), under the local profile -
 * {@link ConsoleCodeSender} (the code is just printed to the log).
 */
public interface VerificationCodeSender {

    void sendOtpEmail(String to, String code);

    void sendPasswordResetEmail(String to, String code);
}
