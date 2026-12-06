package com.canchas.web.service;

import com.canchas.web.config.PasswordResetProperties;
import com.canchas.web.model.PasswordResetToken;
import com.canchas.web.model.User;
import com.canchas.web.repository.PasswordResetTokenRepository;
import com.canchas.web.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetTokenServiceTest {
    @Mock private PasswordResetTokenRepository tokenRepository;
    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;

    private PasswordResetTokenService service;
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-05T15:00:00Z"), ZoneId.of("America/Lima"));

    @BeforeEach
    void setUp() {
        PasswordResetProperties properties = new PasswordResetProperties();
        service = new PasswordResetTokenService(tokenRepository, userRepository, passwordEncoder, properties, clock);
    }

    @Test
    void issuesRandomTokenButPersistsOnlyItsHashAndExpiresIt() {
        User user = userWithEmail("client@example.com");
        when(userRepository.findActiveClientByEmailIgnoreCase("client@example.com")).thenReturn(Optional.of(user));
        when(tokenRepository.save(any(PasswordResetToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var issued = service.issueForEmail(" CLIENT@example.com ").orElseThrow();
        ArgumentCaptor<PasswordResetToken> captor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).save(captor.capture());
        PasswordResetToken stored = captor.getValue();

        assertEquals("client@example.com", issued.email());
        assertEquals(43, issued.rawToken().length());
        assertNotEquals(issued.rawToken(), stored.getTokenHash());
        assertEquals(64, stored.getTokenHash().length());
        assertEquals(20, java.time.Duration.between(stored.getCreatedAt(), stored.getExpiresAt()).toMinutes());
        verify(tokenRepository).invalidatePendingForUser(eq(user.getId()), any());
    }

    @Test
    void sendsToLowercaseAddressEvenWhenStoredWithUppercase() {
        User user = userWithEmail("U23254556@utp.edu.pe");
        when(userRepository.findActiveClientByEmailIgnoreCase("u23254556@utp.edu.pe")).thenReturn(Optional.of(user));
        when(tokenRepository.save(any(PasswordResetToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var issued = service.issueForEmail("U23254556@utp.edu.pe").orElseThrow();

        assertEquals("u23254556@utp.edu.pe", issued.email());
    }

    @Test
    void acceptsValidToken() {
        when(tokenRepository.findByTokenHashAndUsedAtIsNullAndExpiresAtAfter(anyString(), any())).thenReturn(Optional.of(new PasswordResetToken()));
        assertTrue(service.isUsable("A".repeat(43)));
    }

    @Test
    void rejectsExpiredToken() {
        when(tokenRepository.findByTokenHashAndUsedAtIsNullAndExpiresAtAfter(anyString(), any())).thenReturn(Optional.empty());
        assertFalse(service.isUsable("A".repeat(43)));
    }

    @Test
    void rejectsAlreadyUsedToken() {
        // Used tokens are excluded by the repository's used_at IS NULL lookup.
        when(tokenRepository.findByTokenHashAndUsedAtIsNullAndExpiresAtAfter(anyString(), any())).thenReturn(Optional.empty());
        assertFalse(service.isUsable("A".repeat(43)));
    }

    @Test
    void resetEncodesPasswordAndAtomicallyConsumesToken() {
        User user = userWithEmail("client@example.com");
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        when(tokenRepository.findByTokenHashAndUsedAtIsNullAndExpiresAtAfter(anyString(), any())).thenReturn(Optional.of(token));
        when(tokenRepository.consumeIfUsable(anyString(), any())).thenReturn(1);
        when(passwordEncoder.encode("NewSecurePassword123")).thenReturn("bcrypt-hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertTrue(service.resetPassword("A".repeat(43), "NewSecurePassword123"));
        assertEquals("bcrypt-hash", user.getPassword());
        verify(tokenRepository).consumeIfUsable(anyString(), any());
        verify(userRepository).save(user);
    }

    private static User userWithEmail(String email) {
        User user = new User();
        user.setId(42L);
        user.setEmail(email);
        user.setUsername("client");
        return user;
    }
}
