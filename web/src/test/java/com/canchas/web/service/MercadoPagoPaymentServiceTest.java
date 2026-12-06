package com.canchas.web.service;

import com.canchas.web.config.MercadoPagoProperties;
import com.canchas.web.dto.AvailableSlotDTO;
import com.canchas.web.model.*;
import com.canchas.web.repository.*;
import org.springframework.beans.factory.ObjectProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MercadoPagoPaymentServiceTest {
    @Mock MercadoPagoOrdersGateway gateway;
    @Mock MercadoPagoProperties properties;
    @Mock ReservationPaymentRepository payments;
    @Mock ReservationRepository reservations;
    @Mock CourtRepository courts;
    @Mock ReservationHoldRepository holds;
    @Mock ReservationSlotRules slotRules;
    @Mock ObjectProvider<MercadoPagoPaymentService> self;
    MercadoPagoPaymentService service;
    Reservation reservation;
    ReservationPayment payment;
    final Clock clock = Clock.fixed(Instant.parse("2026-04-01T15:00:00Z"), ZoneId.of("America/Lima"));

    @BeforeEach void setUp() {
        service = new MercadoPagoPaymentService(gateway, properties, payments, reservations, courts, holds, slotRules, clock, self);
        User client = new User(); client.setId(9L);
        reservation = new Reservation(); reservation.setId(12L); reservation.setClient(client);
        reservation.setStatus(Reservation.ReservationStatus.PENDIENTE); reservation.setTotalAmount(new BigDecimal("60.00"));
        reservation.setReservationDate(LocalDateTime.now(clock).toLocalDate().plusDays(1));
        reservation.setStartTime(java.time.LocalTime.of(10, 0));
        reservation.setCourt(new Court()); reservation.getCourt().setId(4L);
        payment = new ReservationPayment(); payment.setReservation(reservation); payment.setProviderOrderId("ord-1");
        payment.setAmount(new BigDecimal("60.00")); payment.setStatus(ReservationPayment.Status.PENDING);
        payment.setExpiresAt(LocalDateTime.now(clock).plusMinutes(10));
        when(payments.lockByReservationId(12L)).thenReturn(Optional.of(payment));
    }

    @Test void approvedOrderMarksReservationPaidOnlyAfterRemoteVerification() {
        when(self.getObject()).thenReturn(service);
        when(payments.findByReservationId(12L)).thenReturn(Optional.of(payment));
        when(gateway.get("ord-1")).thenReturn(order("ord-1", "12", "processed", "60.00", "60.00", "PEN", false));
        service.verifyReturn(12L, 9L);
        assertEquals(ReservationPayment.Status.PAID, payment.getStatus());
        assertEquals(Reservation.ReservationStatus.CONFIRMADO, reservation.getStatus());
        verify(gateway).get("ord-1");
    }

    @Test void rejectedOrderDoesNotConfirmReservation() {
        service.applyVerifiedOrder(12L, 9L, order("ord-1", "12", "rejected", "60.00", "0.00", "PEN", false));
        assertEquals(ReservationPayment.Status.REJECTED, payment.getStatus());
        assertEquals(Reservation.ReservationStatus.PENDIENTE, reservation.getStatus());
    }

    @Test void mismatchedAmountOrReferenceNeverMarksPaymentPaid() {
        service.applyVerifiedOrder(12L, 9L, order("ord-1", "12", "processed", "59.00", "60.00", "PEN", false));
        assertEquals(ReservationPayment.Status.PENDING, payment.getStatus());
        service.applyVerifiedOrder(12L, 9L, order("ord-1", "other", "processed", "60.00", "60.00", "PEN", false));
        assertEquals(ReservationPayment.Status.PENDING, payment.getStatus());
    }

    @Test void liveModeOrderIsNotAccepted() {
        service.applyVerifiedOrder(12L, 9L, order("ord-1", "12", "processed", "60.00", "60.00", "PEN", true));
        assertEquals(ReservationPayment.Status.PENDING, payment.getStatus());
        assertEquals(Reservation.ReservationStatus.PENDIENTE, reservation.getStatus());
    }

    @Test void lateApprovedPaymentReactivatesOnlyWhenSlotIsFree() {
        reservation.setStatus(Reservation.ReservationStatus.CANCELADO);
        payment.setStatus(ReservationPayment.Status.EXPIRED);
        payment.setExpiresAt(LocalDateTime.now(clock).minusMinutes(1));
        when(courts.findByIdForUpdate(4L)).thenReturn(Optional.of(reservation.getCourt()));
        when(holds.findFirstByReservationId(12L)).thenReturn(Optional.empty());
        when(slotRules.validate(any(), any(), any(), isNull())).thenReturn(new AvailableSlotDTO());
        service.applyVerifiedOrder(12L, 9L, order("ord-1", "12", "processed", "60.00", "60.00", "PEN", null));
        assertEquals(ReservationPayment.Status.PAID, payment.getStatus());
        assertEquals(Reservation.ReservationStatus.CONFIRMADO, reservation.getStatus());
    }

    @Test void lateApprovedPaymentIsFlaggedForReviewWhenSlotIsTaken() {
        reservation.setStatus(Reservation.ReservationStatus.CANCELADO);
        payment.setStatus(ReservationPayment.Status.EXPIRED);
        payment.setExpiresAt(LocalDateTime.now(clock).minusMinutes(1));
        when(courts.findByIdForUpdate(4L)).thenReturn(Optional.of(reservation.getCourt()));
        when(holds.findFirstByReservationId(12L)).thenReturn(Optional.empty());
        when(slotRules.validate(any(), any(), any(), isNull())).thenThrow(new RuntimeException("taken"));
        service.applyVerifiedOrder(12L, 9L, order("ord-1", "12", "processed", "60.00", "60.00", "PEN", null));
        assertEquals(ReservationPayment.Status.PAID_REVIEW, payment.getStatus());
        assertEquals(Reservation.ReservationStatus.CANCELADO, reservation.getStatus());
    }

    private MercadoPagoOrdersGateway.RemoteOrder order(String id, String ref, String status, String amount,
                                                       String paid, String currency, Boolean live) {
        return new MercadoPagoOrdersGateway.RemoteOrder(id, ref, status, amount, paid, currency, "https://checkout", live);
    }
}
