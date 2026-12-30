package com.dj.limits.service;

import com.dj.limits.dto.ReservationRequest;
import com.dj.limits.dto.ReservationResponse;
import com.dj.limits.dto.ReservationResult;
import com.dj.limits.entity.AccountLimit;
import com.dj.limits.entity.Reservation;
import com.dj.limits.entity.ReservationStatus;
import com.dj.limits.exception.AccountLimitNotFoundException;
import com.dj.limits.exception.DailyLimitExceededException;
import com.dj.limits.exception.PaymentReferenceConflictException;
import com.dj.limits.exception.ReservationNotFoundException;
import com.dj.limits.repository.AccountLimitRepository;
import com.dj.limits.repository.ReservationRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationService {

    private final AccountLimitRepository limits;
    private final ReservationRepository reservations;
    private final Clock clock;

    @Transactional
    public ReservationResult reserve(ReservationRequest request) {
        // Row lock on the account: concurrent requests queue here, whichever pod they reach.
        var limit = limits.findForUpdate(request.accountId())
                .orElseThrow(() -> new AccountLimitNotFoundException(request.accountId()));

        return reservations.findByPaymentReference(request.paymentReference())
                .map(existing -> replay(existing, request))
                .orElseGet(() -> create(limit, request));
    }

    @Transactional
    public ReservationResponse release(UUID id) {
        var reservation = reservations.findForUpdate(id).orElseThrow(() -> new ReservationNotFoundException(id));
        if (!reservation.isReleased()) {
            reservation.release(clock.instant());
            log.info("Reservation released id={}", id);
        }
        return ReservationResponse.from(reservation);
    }

    private ReservationResult replay(Reservation existing, ReservationRequest request) {
        if (!existing.matches(request.accountId(), request.amount())) {
            throw new PaymentReferenceConflictException(request.paymentReference());
        }
        return new ReservationResult(ReservationResponse.from(existing), false);
    }

    private ReservationResult create(AccountLimit limit, ReservationRequest request) {
        var today = LocalDate.now(clock);
        var usedToday = reservations.sumAmount(limit.getAccountId(), today, ReservationStatus.RESERVED)
                .orElse(BigDecimal.ZERO);
        var remaining = limit.getDailyLimit().subtract(usedToday).max(BigDecimal.ZERO);
        if (request.amount().compareTo(remaining) > 0) {
            throw new DailyLimitExceededException(request.amount(), remaining);
        }

        var reservation = save(Reservation.reserve(limit.getAccountId(), request.paymentReference(),
                request.amount(), today, clock.instant()));
        log.info("Amount reserved id={} accountId={}", reservation.getId(), reservation.getAccountId());
        return new ReservationResult(ReservationResponse.from(reservation), true);
    }

    private Reservation save(Reservation reservation) {
        try {
            return reservations.saveAndFlush(reservation);
        } catch (DataIntegrityViolationException ex) {
            // Another account used the same reference at the same moment.
            throw new PaymentReferenceConflictException(reservation.getPaymentReference());
        }
    }
}
