package com.canchas.web.service;

import lombok.RequiredArgsConstructor;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.mail.MailException;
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
            } catch (MailException exception) {
                // Do not log the exception: SMTP errors can contain recipient or message data.
                tokenService.invalidate(issued.tokenHash());
                log.warn("Password reset email delivery failed");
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
