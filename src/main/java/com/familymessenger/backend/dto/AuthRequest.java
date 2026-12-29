package com.familymessenger.backend.dto;

import com.familymessenger.backend.util.EmailNormalizer;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * DTO для запросов аутентификации (регистрация и логин)
 * DTO for authentication requests (registration and login)
 */
@Data
public class AuthRequest {

    @NotBlank(message = "Username is required / Имя пользователя обязательно")
    @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters / Имя пользователя должно быть от 3 до 50 символов")
    private String username;

    @Email(message = "Invalid email format / Неверный формат email")
    private String email;

    @NotBlank(message = "Password is required / Пароль обязателен")
    @Size(min = 8, max = 100, message = "Password must be at least 8 characters / Пароль должен быть минимум 8 символов")
    @Pattern(
            regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
            message = "Password must contain an uppercase letter, a lowercase letter and a digit / Пароль должен содержать заглавную и строчную буквы, а также цифру"
    )
    private String password;

    /**
     * Почта приводится к одному виду ещё до проверки формата: клавиатура
     * телефона часто добавляет пробел в конце
     * The email is normalized before the format check: phone keyboards often
     * append a trailing space
     */
    public void setEmail(String email) {
        this.email = EmailNormalizer.normalize(email);
    }
}
