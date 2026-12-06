package com.canchas.web.repository;

import com.canchas.web.model.ReservationPayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ReservationPaymentRepository extends JpaRepository<ReservationPayment, Long> {
    Optional<ReservationPayment> findByReservationId(Long reservationId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM ReservationPayment p JOIN FETCH p.reservation WHERE p.reservation.id = :reservationId")
    Optional<ReservationPayment> lockByReservationId(@Param("reservationId") Long reservationId);
    @Query("SELECT p FROM ReservationPayment p JOIN FETCH p.reservation WHERE p.providerOrderId = :orderId")
    Optional<ReservationPayment> findByProviderOrderId(@Param("orderId") String orderId);
    @Query("SELECT p.id FROM ReservationPayment p WHERE p.status IN (com.canchas.web.model.ReservationPayment.Status.PENDING, com.canchas.web.model.ReservationPayment.Status.REJECTED) AND p.expiresAt <= :now")
    List<Long> findExpiredPendingIds(@Param("now") LocalDateTime now);
}
