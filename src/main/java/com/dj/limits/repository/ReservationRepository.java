package com.dj.limits.repository;

import com.dj.limits.entity.Reservation;
import com.dj.limits.entity.ReservationStatus;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface ReservationRepository extends JpaRepository<Reservation, UUID> {

    Optional<Reservation> findByPaymentReference(String paymentReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reservation r where r.id = :id")
    Optional<Reservation> findForUpdate(UUID id);

    @Query("""
            select sum(r.amount) from Reservation r
            where r.accountId = :accountId and r.reservationDate = :reservationDate and r.status = :status
            """)
    Optional<BigDecimal> sumAmount(UUID accountId, LocalDate reservationDate, ReservationStatus status);
}
