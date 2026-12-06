package com.canchas.web.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MercadoPagoSdkOrdersGatewayTest {

    private static final LocalDateTime EXPIRES = LocalDateTime.of(2026, 12, 6, 17, 25, 24, 407_812_000);

    @Test
    void expirationIsSentInWholeSeconds() {
        // Regression: Mercado Pago rejected 'PT19M59.976249434S' with HTTP 400.
        LocalDateTime now = EXPIRES.minusMinutes(20).plusNanos(23_750_566);
        assertEquals("PT19M59S", MercadoPagoSdkOrdersGateway.expirationDuration(now, EXPIRES).toString());
    }

    @Test
    void lessThanOneSecondLeftIsExpired() {
        assertThrows(IllegalStateException.class,
                () -> MercadoPagoSdkOrdersGateway.expirationDuration(EXPIRES.minusNanos(500_000_000), EXPIRES));
    }

    @Test
    void pastExpirationIsExpired() {
        assertThrows(IllegalStateException.class,
                () -> MercadoPagoSdkOrdersGateway.expirationDuration(EXPIRES.plusMinutes(1), EXPIRES));
    }
}
