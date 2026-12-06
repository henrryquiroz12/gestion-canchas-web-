package com.canchas.web.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Envía correos mediante la API HTTPS de Resend (puerto 443), porque el SMTP saliente
 * está bloqueado en Railway. La clave y el remitente se leen de variables de entorno.
 */
@Component
public class ResendEmailGateway {
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    private final RestClient restClient;
    private final String apiKey;
    private final String from;

    @Autowired
    public ResendEmailGateway(@Value("${fqs.mail.resend.api-key:}") String apiKey,
                              @Value("${fqs.mail.from:}") String from,
                              @Value("${fqs.mail.resend.base-url:https://api.resend.com}") String baseUrl) {
        this(RestClient.builder().requestFactory(defaultRequestFactory()), apiKey, from, baseUrl);
    }

    ResendEmailGateway(RestClient.Builder builder, String apiKey, String from, String baseUrl) {
        this.restClient = builder.baseUrl(baseUrl).build();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.from = from == null ? "" : from.trim();
    }

    public void send(String recipient, String subject, String plainText, String html) {
        if (apiKey.isEmpty() || from.isEmpty()) {
            throw new PasswordResetEmailException(
                    "Envío de correo no configurado", "MissingConfiguration", null);
        }
        Map<String, Object> body = Map.of(
                "from", from,
                "to", List.of(recipient),
                "subject", subject,
                "text", plainText,
                "html", html);
        try {
            restClient.post()
                    .uri("/emails")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException exception) {
            throw new PasswordResetEmailException("El proveedor de correo rechazó el envío",
                    exception.getClass().getName(), exception.getStatusCode().value());
        } catch (RuntimeException exception) {
            throw new PasswordResetEmailException("No fue posible contactar al proveedor de correo",
                    exception.getClass().getName(), null);
        }
    }

    private static JdkClientHttpRequestFactory defaultRequestFactory() {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(READ_TIMEOUT);
        return factory;
    }
}
