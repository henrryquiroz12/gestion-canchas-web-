package com.canchas.web.service;

import lombok.RequiredArgsConstructor;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PasswordResetService {
    private static final Logger log = LogManager.getLogger(PasswordResetService.class);
    private final PasswordResetTokenService tokenService;
    private final PasswordResetEmailSender emailSender;

    public void requestReset(String email) {
        tokenService.issueForEmail(email).ifPresent(issued -> {
            try {
                emailSender.send(issued.email(), issued.fullName(), issued.rawToken());
            } catch (PasswordResetEmailException exception) {
                // Solo la clase y el código HTTP: nunca la clave, el token, el destinatario ni el cuerpo.
                tokenService.invalidate(issued.tokenHash());
                log.warn("Password reset email delivery failed: exceptionClass={}, httpStatus={}",
                        exception.getFailureType(),
                        exception.getHttpStatus() == null ? "n/a" : exception.getHttpStatus());
            } catch (RuntimeException exception) {
                tokenService.invalidate(issued.tokenHash());
                log.warn("Password reset email delivery failed: exceptionClass={}, httpStatus=n/a",
                        exception.getClass().getName());
            }
        });
    }

    public boolean isTokenUsable(String token) {
        return tokenService.isUsable(token);
    }

    public boolean resetPassword(String token, String password) {
        return tokenService.resetPassword(token, password);
    }
}
