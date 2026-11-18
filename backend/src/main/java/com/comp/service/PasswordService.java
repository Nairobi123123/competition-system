package com.comp.service;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;

@Service
public class PasswordService {

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private static final char[] TEMP_PASSWORD_CHARS =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789".toCharArray();
    private final SecureRandom secureRandom = new SecureRandom();

    public boolean matches(String rawPassword, String storedPassword) {
        if (rawPassword == null || storedPassword == null || storedPassword.isBlank()) return false;
        if (isBcrypt(storedPassword)) return encoder.matches(rawPassword, storedPassword);
        return storedPassword.equals(rawPassword);
    }

    public boolean needsUpgrade(String storedPassword) {
        return storedPassword != null && !storedPassword.isBlank() && !isBcrypt(storedPassword);
    }

    public String encode(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    public String temporaryPassword() {
        StringBuilder value = new StringBuilder("Tmp@");
        for (int i = 0; i < 10; i++) {
            value.append(TEMP_PASSWORD_CHARS[secureRandom.nextInt(TEMP_PASSWORD_CHARS.length)]);
        }
        return value.toString();
    }

    private boolean isBcrypt(String password) {
        return password.startsWith("$2a$") || password.startsWith("$2b$") || password.startsWith("$2y$");
    }
}
