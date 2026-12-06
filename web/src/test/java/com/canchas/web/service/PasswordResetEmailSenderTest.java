package com.canchas.web.service;

import com.canchas.web.config.PasswordResetProperties;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class PasswordResetEmailSenderTest {
    @Test
    void buildsResetLinkAndDelegatesToGatewayWithEscapedHtml() {
        ResendEmailGateway gateway = mock(ResendEmailGateway.class);
        PasswordResetProperties properties = new PasswordResetProperties();
        properties.setBaseUrl("https://fqs.example.com/");
        properties.setTokenLifetime(Duration.ofMinutes(20));
        PasswordResetEmailSender sender = new PasswordResetEmailSender(gateway, properties);

        sender.send("client@example.com", "<Ana>", "tok_en+1");

        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(gateway).send(eq("client@example.com"), eq(PasswordResetEmailSender.SUBJECT), text.capture(), html.capture());
        assertThat(text.getValue())
                .contains("https://fqs.example.com/restablecer-contrasena?token=tok_en%2B1")
                .contains("20 minutos");
        assertThat(html.getValue())
                .contains("Hola &lt;Ana&gt;,")
                .doesNotContain("<Ana>")
                .contains("href=\"https://fqs.example.com/restablecer-contrasena?token=tok_en%2B1\"");
    }
}
