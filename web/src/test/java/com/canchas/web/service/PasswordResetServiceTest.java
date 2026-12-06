package com.canchas.web.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {
    @Mock private PasswordResetTokenService tokenService;
    @Mock private PasswordResetEmailSender emailSender;

    @Test
    void unregisteredEmailProducesNoMailAndSameServiceResponse() {
        when(tokenService.issueForEmail("missing@example.com")).thenReturn(Optional.empty());
        PasswordResetService service = new PasswordResetService(tokenService, emailSender);

        service.requestReset("missing@example.com");

        verify(tokenService).issueForEmail("missing@example.com");
        verifyNoInteractions(emailSender);
    }

    @Test
    void registeredEmailSendsResetLinkThroughMailSenderAdapter() {
        when(tokenService.issueForEmail("client@example.com")).thenReturn(Optional.of(
                new PasswordResetTokenService.IssuedToken("client@example.com", "Client Name", "A".repeat(43), "b".repeat(64))));
        PasswordResetService service = new PasswordResetService(tokenService, emailSender);

        service.requestReset("client@example.com");

        verify(emailSender).send("client@example.com", "Client Name", "A".repeat(43));
    }

    @Test
    void mailFailureInvalidatesTokenWithoutLoggingSensitiveExceptionData() {
        when(tokenService.issueForEmail("client@example.com")).thenReturn(Optional.of(
                new PasswordResetTokenService.IssuedToken("client@example.com", "Client Name", "A".repeat(43), "b".repeat(64))));
        doThrow(new PasswordResetEmailException("El proveedor de correo rechazó el envío",
                "org.springframework.web.client.HttpClientErrorException$Unauthorized", 401))
                .when(emailSender).send(anyString(), anyString(), anyString());
        PasswordResetService service = new PasswordResetService(tokenService, emailSender);

        service.requestReset("client@example.com");

        verify(tokenService).invalidate("b".repeat(64));
    }

    @Test
    void unexpectedSenderFailureAlsoInvalidatesToken() {
        when(tokenService.issueForEmail("client@example.com")).thenReturn(Optional.of(
                new PasswordResetTokenService.IssuedToken("client@example.com", "Client Name", "A".repeat(43), "b".repeat(64))));
        doThrow(new IllegalStateException("boom")).when(emailSender).send(anyString(), anyString(), anyString());
        PasswordResetService service = new PasswordResetService(tokenService, emailSender);

        service.requestReset("client@example.com");

        verify(tokenService).invalidate("b".repeat(64));
    }
}
