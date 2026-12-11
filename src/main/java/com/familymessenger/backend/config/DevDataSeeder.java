package com.familymessenger.backend.config;

import com.familymessenger.backend.entity.User;
import com.familymessenger.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Только для локальной разработки: при старте создаёт уже одобренных
 * тестовых пользователей, если их ещё нет. Профиль local никогда не деплоится.
 * Local development only: on startup creates already-approved test users if
 * they don't exist yet. The local profile is never deployed.
 */
@Slf4j
@Component
@Profile("local")
@RequiredArgsConstructor
public class DevDataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        create("admin", "admin@bonds.local", "admin12345", true);
        create("olha", "olha@bonds.local", "test12345", false);
        create("theodor", "theodor@bonds.local", "test12345", false);
    }

    private void create(String username, String email, String password, boolean superadmin) {
        if (userRepository.existsByUsername(username)) {
            return;
        }
        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(password));
        user.setApproved(true);
        user.setSuperadmin(superadmin);
        userRepository.save(user);
        log.warn("[DEV] Создан тестовый пользователь / test user created: {} / {}", username, password);
    }
}
