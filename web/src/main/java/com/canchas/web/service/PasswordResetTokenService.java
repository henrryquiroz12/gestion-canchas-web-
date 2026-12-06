package com.canchas.web.service;

import com.canchas.web.config.PasswordResetProperties;
import com.canchas.web.model.PasswordResetToken;
import com.canchas.web.model.User;
import com.canchas.web.repository.PasswordResetTokenRepository;
import com.canchas.web.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PasswordResetTokenService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final PasswordResetTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetProperties properties;
    private final Clock clock;

    @Transactional
    public Optional<IssuedToken> issueForEmail(String email) {
        String normalizedEmail = normalizeEmail(email);
        Optional<User> matchingUser = userRepository.findActiveClientByEmailIgnoreCase(normalizedEmail);
        if (matchingUser.isEmpty()) return Optional.empty();

        User user = matchingUser.get();
        LocalDateTime now = now();
        Duration lifetime = properties.getTokenLifetime();
        if (lifetime == null || lifetime.isZero() || lifetime.isNegative()) {
            throw new IllegalStateException("Password reset token lifetime must be positive");
        }

        tokenRepository.invalidatePendingForUser(user.getId(), now);
        byte[] randomToken = new byte[32];
        SECURE_RANDOM.nextBytes(randomToken);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomToken);
        String tokenHash = hash(rawToken);

        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setTokenHash(tokenHash);
        token.setCreatedAt(now);
        token.setExpiresAt(now.plus(lifetime));
        tokenRepository.save(token);

        // gmail.com, hotmail.com y utp.edu.pe no distinguen mayúsculas; Resend sí compara el texto exacto.
        return Optional.of(new IssuedToken(normalizeEmail(user.getEmail()), user.getFullName(), rawToken, tokenHash));
    }

    @Transactional(readOnly = true)
    public boolean isUsable(String rawToken) {
        if (!isWellFormed(rawToken)) return false;
        return tokenRepository.findByTokenHashAndUsedAtIsNullAndExpiresAtAfter(hash(rawToken), now()).isPresent();
    }

    @Transactional
    public boolean resetPassword(String rawToken, String newPassword) {
        if (!isWellFormed(rawToken) || newPassword == null || newPassword.isBlank()) return false;
        String tokenHash = hash(rawToken);
        LocalDateTime now = now();
        Optional<PasswordResetToken> matching = tokenRepository.findByTokenHashAndUsedAtIsNullAndExpiresAtAfter(tokenHash, now);
        if (matching.isEmpty()) return false;

        // Atomic compare-and-set: concurrent submissions can consume the token only once.
        if (tokenRepository.consumeIfUsable(tokenHash, now) != 1) return false;
        User user = matching.get().getUser();
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        return true;
    }

    @Transactional
    public void invalidate(String tokenHash) {
        if (tokenHash != null && tokenHash.matches("[a-f0-9]{64}")) {
            tokenRepository.invalidateByHash(tokenHash, now());
        }
    }

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private static boolean isWellFormed(String token) {
        return token != null && token.length() == 43 && token.matches("[A-Za-z0-9_-]{43}");
    }

    private static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    public record IssuedToken(String email, String fullName, String rawToken, String tokenHash) {}
}
