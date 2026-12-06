package com.canchas.web.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "reservation_payments")
@Getter @Setter
public class ReservationPayment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reservation_id", nullable = false, unique = true)
    private Reservation reservation;
    @Column(name = "provider_order_id", unique = true, length = 80)
    private String providerOrderId;
    @Column(name = "idempotency_key", nullable = false, unique = true, length = 36)
    private String idempotencyKey;
    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal amount;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24)
    private Status status;
    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;
    @Column(name = "paid_at")
    private LocalDateTime paidAt;
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public enum Status { PENDING, PAID, REJECTED, EXPIRED, PAID_REVIEW }
}
