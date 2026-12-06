package com.canchas.web.service;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.Gson;
import com.mercadopago.client.order.OrderClient;
import com.mercadopago.client.order.OrderCreateRequest;
import com.mercadopago.core.MPRequestOptions;
import com.mercadopago.exceptions.MPApiException;
import com.mercadopago.resources.order.Order;
import com.canchas.web.config.MercadoPagoProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.time.ZoneOffset;
import java.time.Duration;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

@Component @RequiredArgsConstructor
public class MercadoPagoSdkOrdersGateway implements MercadoPagoOrdersGateway {
    private static final Logger log = Logger.getLogger(MercadoPagoSdkOrdersGateway.class.getName());
    private final MercadoPagoProperties properties;
    private final OrderClient client = new OrderClient();
    private final Gson gson = new Gson().newBuilder().setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES).create();

    private MPRequestOptions options(String idempotencyKey) {
        return MPRequestOptions.builder().accessToken(properties.getAccessToken())
                .connectionTimeout(5000).socketTimeout(10000).maxRetries(1)
                .customHeaders(idempotencyKey == null ? Map.of() : Map.of("X-Idempotency-Key", idempotencyKey)).build();
    }

    @Override public CreatedOrder create(CreateOrder request) {
        try {
            String base = request.publicBaseUrl().replaceAll("/$", "");
            Duration remaining = expirationDuration(java.time.LocalDateTime.now(ZoneId.of("America/Lima")), request.expiresAt());
            String json = """
                    {"type":"online","processing_mode":"manual","capture_mode":"automatic_async",
                     "total_amount":"%s","currency":"PEN","external_reference":"%s",
                     "description":"Reserva de cancha %s","expiration_time":"%s",
                     "payer":{"email":"%s"},
                     "items":[{"title":"%s","quantity":1,"unit_price":"%s"}],
                     "config":{"online":{"success_url":"%s/cliente/reservas/%s/pago/retorno",
                       "pending_url":"%s/cliente/reservas/%s/pago/retorno",
                       "failure_url":"%s/cliente/reservas/%s/pago/retorno","auto_return":"approved"}}}
                    """.formatted(request.amount().toPlainString(), request.reservationId(), escape(request.title()),
                    remaining.toString(),
                    escape(request.payerEmail()), escape(request.title()), request.amount().toPlainString(),
                    base, request.reservationId(), base, request.reservationId(), base, request.reservationId());
            OrderCreateRequest body = gson.fromJson(json, OrderCreateRequest.class);
            Order order = client.create(body, options(request.idempotencyKey()));
            return new CreatedOrder(order.getId(), order.getCheckoutUrl());
        } catch (MPApiException ex) {
            var response = ex.getApiResponse();
            String responseBody = response == null ? "<sin cuerpo de respuesta>" : response.getContent();
            log.log(Level.WARNING,
                    "Error de API al crear order de Mercado Pago. HTTP {0}; mensaje: {1}; cuerpo: {2}",
                    new Object[]{ex.getStatusCode(), ex.getMessage(), responseBody});
            throw new IllegalStateException("No se pudo iniciar el pago. Inténtalo nuevamente.");
        } catch (Exception ex) {
            log.log(Level.WARNING, "No fue posible crear la orden de Mercado Pago: {0}: {1}",
                    new Object[]{ex.getClass().getSimpleName(), ex.getMessage()});
            throw new IllegalStateException("No se pudo iniciar el pago. Inténtalo nuevamente.");
        }
    }

    @Override public RemoteOrder get(String orderId) {
        try {
            Order order = client.get(orderId, options(null));
            Boolean liveMode = null;
            try {
                String content = order.getResponse().getContent();
                var root = com.google.gson.JsonParser.parseString(content).getAsJsonObject();
                if (root.has("live_mode")) {
                    try { liveMode = root.get("live_mode").getAsBoolean(); }
                    catch (RuntimeException invalidFlag) { liveMode = true; }
                }
            } catch (RuntimeException ignored) { /* The documented order response omits live_mode. */ }
            return new RemoteOrder(order.getId(), order.getExternalReference(), order.getStatus(),
                    order.getTotalAmount(), order.getTotalPaidAmount(), order.getCurrency(), order.getCheckoutUrl(), liveMode);
        } catch (Exception ex) {
            log.log(Level.WARNING, "No fue posible consultar la orden de Mercado Pago.");
            throw new IllegalStateException("No fue posible verificar el estado del pago.");
        }
    }

    /** Mercado Pago only accepts whole-second ISO 8601 durations (PT19M59S, not PT19M59.97S). */
    static Duration expirationDuration(java.time.LocalDateTime now, java.time.LocalDateTime expiresAt) {
        Duration remaining = Duration.between(now, expiresAt).withNanos(0);
        if (remaining.isNegative() || remaining.isZero()) throw new IllegalStateException("Order expired before creation.");
        return remaining;
    }

    private static String escape(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
