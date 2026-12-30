package com.dj.limits.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "reservation")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID accountId;

    @Column(nullable = false, unique = true, length = 64, updatable = false)
    private String paymentReference;

    @Column(nullable = false, precision = 19, scale = 2, updatable = false)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReservationStatus status;

    @Column(nullable = false, updatable = false)
    private LocalDate reservationDate;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant releasedAt;

    public static Reservation reserve(UUID accountId, String paymentReference, BigDecimal amount,
                                      LocalDate reservationDate, Instant createdAt) {
        var reservation = new Reservation();
        reservation.accountId = accountId;
        reservation.paymentReference = paymentReference;
        reservation.amount = amount.setScale(2);
        reservation.status = ReservationStatus.RESERVED;
        reservation.reservationDate = reservationDate;
        reservation.createdAt = createdAt;
        return reservation;
    }

    public boolean matches(UUID accountId, BigDecimal amount) {
        return this.accountId.equals(accountId) && this.amount.compareTo(amount) == 0;
    }

    public void release(Instant releasedAt) {
        this.status = ReservationStatus.RELEASED;
        this.releasedAt = releasedAt;
    }

    public boolean isReleased() {
        return status == ReservationStatus.RELEASED;
    }
}
