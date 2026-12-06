package com.canchas.web.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Boundary around the provider SDK so application tests never need a live account. */
public interface MercadoPagoOrdersGateway {
    CreatedOrder create(CreateOrder request);
    RemoteOrder get(String orderId);

    record CreateOrder(String reservationId, BigDecimal amount, String title, String payerEmail,
                       String publicBaseUrl, LocalDateTime expiresAt, String idempotencyKey) {}
    record CreatedOrder(String id, String checkoutUrl) {}
    record RemoteOrder(String id, String externalReference, String status, String totalAmount,
                       String totalPaidAmount, String currency, String checkoutUrl, Boolean liveMode) {}
}
