package com.canchas.web.service;

import com.canchas.web.config.MercadoPagoProperties;
import com.canchas.web.exception.OperationNotAllowedException;
import com.canchas.web.exception.ResourceNotFoundException;
import com.canchas.web.model.*;
import com.canchas.web.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.ObjectProvider;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;
import java.util.Objects;

@Service @RequiredArgsConstructor
public class MercadoPagoPaymentService {
    private final MercadoPagoOrdersGateway gateway;
    private final MercadoPagoProperties properties;
    private final ReservationPaymentRepository payments;
    private final ReservationRepository reservations;
    private final CourtRepository courts;
    private final ReservationHoldRepository holds;
    private final ReservationSlotRules slotRules;
    private final Clock clock;
    private final ObjectProvider<MercadoPagoPaymentService> self;

    public String start(Long reservationId, Long clientId) {
        if (!"test".equals(properties.getMode())) throw new OperationNotAllowedException("Los pagos en línea están deshabilitados.");
        if (properties.getAccessToken() == null || properties.getAccessToken().isBlank()) throw new OperationNotAllowedException("El pago en línea no está configurado.");
        if (properties.getPublicBaseUrl() == null || properties.getPublicBaseUrl().isBlank()) throw new OperationNotAllowedException("El pago en línea no está configurado.");
        PaymentStart start = self.getObject().prepare(reservationId, clientId);
        MercadoPagoOrdersGateway.CreatedOrder created = gateway.create(new MercadoPagoOrdersGateway.CreateOrder(
                reservationId.toString(), start.amount, start.title, start.email, properties.getPublicBaseUrl(), start.expiresAt, start.key));
        if (created.id() == null || created.id().isBlank() || created.checkoutUrl() == null || created.checkoutUrl().isBlank()) {
            throw new IllegalStateException("Mercado Pago no devolvió un enlace de pago válido.");
        }
        self.getObject().attachOrder(reservationId, created.id());
        return created.checkoutUrl();
    }

    @Transactional
    public PaymentStart prepare(Long reservationId, Long clientId) {
        Reservation reservation = reservations.findById(reservationId).orElseThrow(() -> new ResourceNotFoundException("Reserva no encontrada."));
        if (!reservation.getClient().getId().equals(clientId)) throw new OperationNotAllowedException("No tienes permiso para pagar esta reserva.");
        if (reservation.getStatus() != Reservation.ReservationStatus.PENDIENTE) throw new OperationNotAllowedException("Esta reserva no admite pagos.");
        LocalDateTime now = LocalDateTime.now(clock);
        ReservationPayment payment = payments.findByReservationId(reservationId).orElseGet(() -> {
            ReservationPayment fresh = new ReservationPayment();
            fresh.setReservation(reservation);
            fresh.setAmount(reservation.getTotalAmount());
            fresh.setStatus(ReservationPayment.Status.PENDING);
            fresh.setIdempotencyKey(UUID.randomUUID().toString());
            fresh.setExpiresAt(now.plusMinutes(properties.getPendingMinutes()));
            LocalDateTime slot = LocalDateTime.of(reservation.getReservationDate(), reservation.getStartTime());
            if (slot.isBefore(fresh.getExpiresAt())) fresh.setExpiresAt(slot);
            fresh.setUpdatedAt(now);
            return payments.saveAndFlush(fresh);
        });
        if (payment.getStatus() == ReservationPayment.Status.REJECTED && payment.getExpiresAt().isAfter(now)) {
            payment.setStatus(ReservationPayment.Status.PENDING);
            payment.setIdempotencyKey(UUID.randomUUID().toString());
            payment.setProviderOrderId(null);
            payment.setUpdatedAt(now);
        }
        if (payment.getStatus() != ReservationPayment.Status.PENDING || !payment.getExpiresAt().isAfter(now))
            throw new OperationNotAllowedException("El plazo para pagar esta reserva terminó.");
        String email = reservation.getClient().getPersona().getEmail();
        if (email == null || email.isBlank()) throw new OperationNotAllowedException("Registra un correo en tu cuenta antes de iniciar el pago.");
        return new PaymentStart(payment.getAmount(), "Alquiler de cancha " + reservation.getCourt().getName(),
                email, payment.getExpiresAt(), payment.getIdempotencyKey());
    }

    @Transactional
    public void attachOrder(Long reservationId, String orderId) {
        ReservationPayment payment = payments.lockByReservationId(reservationId).orElseThrow();
        if (payment.getProviderOrderId() == null) payment.setProviderOrderId(orderId);
        else if (!payment.getProviderOrderId().equals(orderId)) throw new IllegalStateException("La orden de pago no coincide con esta reserva.");
        payment.setUpdatedAt(LocalDateTime.now(clock));
    }

    public void verifyReturn(Long reservationId, Long clientId) {
        String orderId = self.getObject().getOrderId(reservationId, clientId);
        MercadoPagoOrdersGateway.RemoteOrder order = gateway.get(orderId);
        self.getObject().applyVerifiedOrder(reservationId, clientId, order);
    }

    @Transactional(readOnly = true)
    public ReservationPayment.Status status(Long reservationId) {
        return payments.findByReservationId(reservationId).map(ReservationPayment::getStatus).orElse(null);
    }

    @Transactional(readOnly = true)
    public String getOrderId(Long reservationId, Long clientId) {
        ReservationPayment payment = payments.findByReservationId(reservationId).orElseThrow(() -> new ResourceNotFoundException("Pago no encontrado."));
        if (!payment.getReservation().getClient().getId().equals(clientId)) throw new OperationNotAllowedException("No tienes permiso para consultar este pago.");
        if (payment.getProviderOrderId() == null) throw new OperationNotAllowedException("El pago aún no tiene una orden asociada.");
        return payment.getProviderOrderId();
    }

    @Transactional
    public void applyVerifiedOrder(Long reservationId, Long clientId, MercadoPagoOrdersGateway.RemoteOrder remote) {
        ReservationPayment payment = payments.lockByReservationId(reservationId).orElseThrow(() -> new ResourceNotFoundException("Pago no encontrado."));
        Reservation reservation = payment.getReservation();
        if (!reservation.getClient().getId().equals(clientId)) throw new OperationNotAllowedException("No tienes permiso para consultar este pago.");
        if (!Objects.equals(remote.id(), payment.getProviderOrderId()) || !Objects.equals(remote.externalReference(), reservationId.toString())) return;
        if (remote.liveMode() != null && remote.liveMode()) return;
        if (!sameAmount(payment.getAmount(), remote.totalAmount())) return;
        if (!"PEN".equals(remote.currency())) return;
        if ("processed".equalsIgnoreCase(remote.status()) && sameAmount(payment.getAmount(), remote.totalPaidAmount())) {
            if (payment.getStatus() == ReservationPayment.Status.PAID || payment.getStatus() == ReservationPayment.Status.PAID_REVIEW) return;
            payment.setPaidAt(LocalDateTime.now(clock));
            payment.setUpdatedAt(LocalDateTime.now(clock));
            boolean expired = !payment.getExpiresAt().isAfter(LocalDateTime.now(clock));
            if (reservation.getStatus() == Reservation.ReservationStatus.PENDIENTE && !expired) {
                payment.setStatus(ReservationPayment.Status.PAID);
                reservation.setStatus(Reservation.ReservationStatus.CONFIRMADO);
            } else if (expired && (reservation.getStatus() == Reservation.ReservationStatus.PENDIENTE ||
                    reservation.getStatus() == Reservation.ReservationStatus.CANCELADO)) {
                reactivateOrReview(payment, reservation);
            } else {
                payment.setStatus(ReservationPayment.Status.PAID_REVIEW);
            }
        } else if ("failed".equalsIgnoreCase(remote.status()) || "rejected".equalsIgnoreCase(remote.status())) {
            if (payment.getStatus() == ReservationPayment.Status.PENDING) payment.setStatus(ReservationPayment.Status.REJECTED);
            payment.setUpdatedAt(LocalDateTime.now(clock));
        }
    }

    private void reactivateOrReview(ReservationPayment payment, Reservation reservation) {
        try {
            // Release our own expired reservation before checking competing holds/reservations.
            reservation.setStatus(Reservation.ReservationStatus.CANCELADO);
            Court lockedCourt = courts.findByIdForUpdate(reservation.getCourt().getId()).orElseThrow();
            var hold = holds.findFirstByReservationId(reservation.getId()).orElse(null);
            String ignoredOwner = hold == null ? null : hold.getOwnerKey();
            slotRules.validate(lockedCourt, reservation.getReservationDate(), reservation.getStartTime(), ignoredOwner);
            reservation.setStatus(Reservation.ReservationStatus.CONFIRMADO);
            payment.setStatus(ReservationPayment.Status.PAID);
            if (hold != null) hold.setStatus(ReservationHold.Status.CONFIRMED);
        } catch (RuntimeException unavailable) {
            payment.setStatus(ReservationPayment.Status.PAID_REVIEW);
        }
    }

    @Scheduled(fixedDelayString = "${FQS_MP_EXPIRY_SCAN_MS:30000}")
    public void expirePendingPayments() {
        for (Long id : payments.findExpiredPendingIds(LocalDateTime.now(clock))) self.getObject().expire(id);
    }

    @Transactional
    public void expire(Long paymentId) {
        ReservationPayment payment = payments.findById(paymentId).orElse(null);
        if (payment == null || (payment.getStatus() != ReservationPayment.Status.PENDING && payment.getStatus() != ReservationPayment.Status.REJECTED) || payment.getExpiresAt().isAfter(LocalDateTime.now(clock))) return;
        Reservation reservation = reservations.findById(payment.getReservation().getId()).orElse(null);
        if (reservation == null) return;
        courts.findByIdForUpdate(reservation.getCourt().getId()).orElseThrow();
        if (reservation.getStatus() == Reservation.ReservationStatus.PENDIENTE)
            reservation.setStatus(Reservation.ReservationStatus.CANCELADO);
        payment.setStatus(ReservationPayment.Status.EXPIRED);
        payment.setUpdatedAt(LocalDateTime.now(clock));
        holds.findFirstByReservationId(reservation.getId()).ifPresent(h -> h.setStatus(ReservationHold.Status.CANCELLED));
    }

    private static boolean sameAmount(BigDecimal expected, String actual) {
        if (actual == null) return false;
        try { return expected.compareTo(new BigDecimal(actual)) == 0; }
        catch (NumberFormatException ex) { return false; }
    }
    public record PaymentStart(BigDecimal amount, String title, String email, LocalDateTime expiresAt, String key) {}
}
