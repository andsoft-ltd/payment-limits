package com.dj.limits.service;

import com.dj.limits.dto.ReservationRequest;
import com.dj.limits.entity.AccountLimit;
import com.dj.limits.entity.Reservation;
import com.dj.limits.entity.ReservationStatus;
import com.dj.limits.exception.AccountLimitNotFoundException;
import com.dj.limits.exception.DailyLimitExceededException;
import com.dj.limits.exception.PaymentReferenceConflictException;
import com.dj.limits.exception.ReservationNotFoundException;
import com.dj.limits.repository.AccountLimitRepository;
import com.dj.limits.repository.ReservationRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    private static final UUID ACCOUNT_ID = UUID.fromString("5b1d0c7e-8f2a-4c1b-9e6d-2a7f4b8c9d10");
    private static final UUID RESERVATION_ID = UUID.fromString("0f8fad5b-d9cb-469f-a165-70867728950e");
    private static final String REFERENCE = "PAY-001";
    private static final Instant NOW = Instant.parse("2026-12-30T10:15:30Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 30);

    @Mock
    private AccountLimitRepository limits;

    @Mock
    private ReservationRepository reservations;

    private ReservationService service;

    @BeforeEach
    void setUp() {
        service = new ReservationService(limits, reservations, Clock.fixed(NOW, ZoneId.of("Europe/London")));
    }

    @Test
    void reservesWhenAmountUsesExactlyTheRemainingLimit() {
        givenLimitAndUsed("1000.00", "900.00");
        when(reservations.saveAndFlush(any(Reservation.class))).thenAnswer(call -> call.getArgument(0));

        var result = service.reserve(request("100"));

        assertThat(result.created()).isTrue();
        assertThat(result.reservation().amount()).isEqualTo("100.00");
        assertThat(result.reservation().status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(result.reservation().reservationDate()).isEqualTo(TODAY);
        assertThat(result.reservation().createdAt()).isEqualTo(NOW);
    }

    @Test
    void rejectsWhenLimitWouldBeExceededByOnePenny() {
        givenLimitAndUsed("1000.00", "900.00");

        assertThatThrownBy(() -> service.reserve(request("100.01")))
                .isInstanceOf(DailyLimitExceededException.class)
                .hasMessageContaining("100.00 GBP");
        verify(reservations, never()).saveAndFlush(any(Reservation.class));
    }

    @Test
    void throwsWhenAccountHasNoLimit() {
        when(limits.findForUpdate(ACCOUNT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.reserve(request("100")))
                .isInstanceOf(AccountLimitNotFoundException.class);
    }

    @Test
    void sameReferenceAndDetailsReturnsTheOriginal() {
        givenLimit("1000.00");
        when(reservations.findByPaymentReference(REFERENCE)).thenReturn(Optional.of(reservation("100.00")));

        var result = service.reserve(request("100"));

        assertThat(result.created()).isFalse();
        assertThat(result.reservation().paymentReference()).isEqualTo(REFERENCE);
        verify(reservations, never()).saveAndFlush(any(Reservation.class));
    }

    @Test
    void sameReferenceWithDifferentAmountIsRejected() {
        givenLimit("1000.00");
        when(reservations.findByPaymentReference(REFERENCE)).thenReturn(Optional.of(reservation("100.00")));

        assertThatThrownBy(() -> service.reserve(request("200")))
                .isInstanceOf(PaymentReferenceConflictException.class);
    }

    @Test
    void uniqueConstraintViolationIsReportedAsReferenceConflict() {
        givenLimitAndUsed("1000.00", "0.00");
        when(reservations.saveAndFlush(any(Reservation.class)))
                .thenThrow(new DataIntegrityViolationException("uk_reservation_payment_reference"));

        assertThatThrownBy(() -> service.reserve(request("100")))
                .isInstanceOf(PaymentReferenceConflictException.class);
    }

    @Test
    void releaseMarksTheReservationReleased() {
        when(reservations.findForUpdate(RESERVATION_ID)).thenReturn(Optional.of(reservation("100.00")));

        var response = service.release(RESERVATION_ID);

        assertThat(response.status()).isEqualTo(ReservationStatus.RELEASED);
        assertThat(response.releasedAt()).isEqualTo(NOW);
        assertThat(response.reservationDate()).isEqualTo(TODAY);
    }

    @Test
    void secondReleaseChangesNothing() {
        var firstRelease = NOW.minusSeconds(60);
        var reservation = reservation("100.00");
        reservation.release(firstRelease);
        when(reservations.findForUpdate(RESERVATION_ID)).thenReturn(Optional.of(reservation));

        var response = service.release(RESERVATION_ID);

        assertThat(response.releasedAt()).isEqualTo(firstRelease);
    }

    @Test
    void throwsWhenReservationIsUnknown() {
        when(reservations.findForUpdate(RESERVATION_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.release(RESERVATION_ID)).isInstanceOf(ReservationNotFoundException.class);
    }

    private void givenLimit(String dailyLimit) {
        when(limits.findForUpdate(ACCOUNT_ID))
                .thenReturn(Optional.of(new AccountLimit(ACCOUNT_ID, new BigDecimal(dailyLimit))));
    }

    private void givenLimitAndUsed(String dailyLimit, String used) {
        givenLimit(dailyLimit);
        when(reservations.findByPaymentReference(REFERENCE)).thenReturn(Optional.empty());
        when(reservations.sumAmount(ACCOUNT_ID, TODAY, ReservationStatus.RESERVED))
                .thenReturn(Optional.of(new BigDecimal(used)));
    }

    private static ReservationRequest request(String amount) {
        return new ReservationRequest(ACCOUNT_ID, REFERENCE, new BigDecimal(amount));
    }

    private static Reservation reservation(String amount) {
        return Reservation.reserve(ACCOUNT_ID, REFERENCE, new BigDecimal(amount), TODAY, NOW);
    }
}
