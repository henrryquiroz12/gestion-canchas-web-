package com.canchas.web.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class ResendEmailGatewayTest {
    private static final String API_KEY = "re_test_key_not_real";
    private static final String BASE_URL = "https://api.resend.test";

    private RestClient.Builder builder;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
    }

    @Test
    void sendsEmailThroughResendApiWithBearerKeyAndJsonBody() {
        ResendEmailGateway gateway = new ResendEmailGateway(builder, API_KEY, "FQS <no-reply@example.com>", BASE_URL);
        server.expect(requestTo(BASE_URL + "/emails"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer " + API_KEY))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.from").value("FQS <no-reply@example.com>"))
                .andExpect(jsonPath("$.to[0]").value("client@example.com"))
                .andExpect(jsonPath("$.subject").value("Asunto"))
                .andExpect(jsonPath("$.text").value("texto"))
                .andExpect(jsonPath("$.html").value("<p>html</p>"))
                .andRespond(withSuccess("{\"id\":\"abc\"}", MediaType.APPLICATION_JSON));

        gateway.send("client@example.com", "Asunto", "texto", "<p>html</p>");

        server.verify();
    }

    @Test
    void providerRejectionExposesOnlyExceptionClassAndHttpStatus() {
        ResendEmailGateway gateway = new ResendEmailGateway(builder, API_KEY, "no-reply@example.com", BASE_URL);
        server.expect(requestTo(BASE_URL + "/emails"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\":\"API key is invalid\"}"));

        assertThatThrownBy(() -> gateway.send("client@example.com", "Asunto", "token-secreto", "<p>token-secreto</p>"))
                .isInstanceOfSatisfying(PasswordResetEmailException.class, exception -> {
                    assertThat(exception.getHttpStatus()).isEqualTo(401);
                    assertThat(exception.getFailureType()).contains("HttpClientErrorException");
                    assertThat(exception.getCause()).isNull();
                    assertThat(exception.getMessage())
                            .doesNotContain(API_KEY, "token-secreto", "client@example.com", "API key is invalid");
                });
    }

    @Test
    void networkFailureHasNoHttpStatus() {
        ResendEmailGateway gateway = new ResendEmailGateway(builder, API_KEY, "no-reply@example.com", BASE_URL);
        server.expect(requestTo(BASE_URL + "/emails"))
                .andRespond(withException(new IOException("connection reset")));

        assertThatThrownBy(() -> gateway.send("client@example.com", "Asunto", "texto", "<p>html</p>"))
                .isInstanceOfSatisfying(PasswordResetEmailException.class, exception -> {
                    assertThat(exception.getHttpStatus()).isNull();
                    assertThat(exception.getFailureType()).contains("ResourceAccessException");
                });
    }

    @Test
    void missingConfigurationFailsWithoutCallingProvider() {
        ResendEmailGateway gateway = new ResendEmailGateway(builder, "", "", BASE_URL);

        assertThatThrownBy(() -> gateway.send("client@example.com", "Asunto", "texto", "<p>html</p>"))
                .isInstanceOfSatisfying(PasswordResetEmailException.class, exception -> {
                    assertThat(exception.getFailureType()).isEqualTo("MissingConfiguration");
                    assertThat(exception.getHttpStatus()).isNull();
                });
        server.verify();
    }
}
