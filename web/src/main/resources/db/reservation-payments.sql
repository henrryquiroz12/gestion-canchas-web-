CREATE TABLE IF NOT EXISTS reservation_payments (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    reservation_id BIGINT NOT NULL,
    provider_order_id VARCHAR(80) NULL,
    idempotency_key CHAR(36) NOT NULL,
    amount DECIMAL(8,2) NOT NULL,
    status VARCHAR(24) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    paid_at DATETIME(6) NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_reservation_payment_reservation UNIQUE (reservation_id),
    CONSTRAINT uk_reservation_payment_order UNIQUE (provider_order_id),
    CONSTRAINT uk_reservation_payment_idempotency UNIQUE (idempotency_key),
    INDEX idx_reservation_payment_expiration (status, expires_at),
    CONSTRAINT fk_reservation_payment_reservation FOREIGN KEY (reservation_id)
        REFERENCES alquileres(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
