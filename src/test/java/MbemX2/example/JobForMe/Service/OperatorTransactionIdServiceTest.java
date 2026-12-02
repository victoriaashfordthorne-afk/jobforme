package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Entity.OperatorTransactionIdReservation;
import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.OperatorTransactionIdReservationRepository;
import MbemX2.example.JobForMe.enums.OperatorTransactionIdSource;
import MbemX2.example.JobForMe.enums.PaymentMethod;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OperatorTransactionIdServiceTest {

    @Mock
    private OperatorTransactionIdReservationRepository reservationRepository;

    @InjectMocks
    private OperatorTransactionIdService service;

    private static Payment payment(long id) {
        Payment payment = mock(Payment.class);
        lenient().when(payment.getId()).thenReturn(id);
        lenient().when(payment.getPaymentMethod()).thenReturn(PaymentMethod.MTN_MOBILE_MONEY);
        return payment;
    }

    // ---------------------------------------------------------------- normalisation

    @Test
    void normaliseRemovesSpacesAndUppercases() {
        assertEquals("OP12-AB.7/X_9", OperatorTransactionIdService.normalise("  op 12-ab.7/x_9 "));
    }

    @Test
    void normaliseAndValidateAcceptsTheAllowedCharacters() {
        assertEquals("MP240101.1234.A1", OperatorTransactionIdService.normaliseAndValidate("mp240101.1234.a1"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "AB1", "OP#12345", "OP'1234", "ÉTÉ12345"})
    void normaliseAndValidateRejectsMissingShortOrInvalidValues(String value) {
        assertThrows(IllegalArgumentException.class,
                () -> OperatorTransactionIdService.normaliseAndValidate(value));
    }

    @Test
    void normaliseAndValidateRejectsMoreThan100Characters() {
        assertThrows(IllegalArgumentException.class,
                () -> OperatorTransactionIdService.normaliseAndValidate("A".repeat(101)));
    }

    // ---------------------------------------------------------------- reservations

    @Test
    void reserveStoresANewReservation() {
        Payment payment = payment(1L);
        User provider = mock(User.class);

        when(reservationRepository.findByPaymentMethodAndOperatorTransactionId(
                PaymentMethod.MTN_MOBILE_MONEY, "OP-123456")).thenReturn(Optional.empty());

        service.reserve(payment, "OP-123456", OperatorTransactionIdSource.PROVIDER_SUBMISSION, provider);

        ArgumentCaptor<OperatorTransactionIdReservation> saved =
                ArgumentCaptor.forClass(OperatorTransactionIdReservation.class);
        verify(reservationRepository).saveAndFlush(saved.capture());

        assertEquals("OP-123456", saved.getValue().getOperatorTransactionId());
        assertEquals(PaymentMethod.MTN_MOBILE_MONEY, saved.getValue().getPaymentMethod());
        assertEquals(OperatorTransactionIdSource.PROVIDER_SUBMISSION, saved.getValue().getSource());
        assertSame(payment, saved.getValue().getPayment());
        assertSame(provider, saved.getValue().getSubmittedBy());
    }

    @Test
    void reserveAcceptsAnIdAlreadyReservedByTheSamePaymentWithoutAddingARow() {
        Payment payment = payment(1L);
        OperatorTransactionIdReservation existing = mock(OperatorTransactionIdReservation.class);
        when(existing.getPayment()).thenReturn(payment);

        when(reservationRepository.findByPaymentMethodAndOperatorTransactionId(
                PaymentMethod.MTN_MOBILE_MONEY, "OP-123456")).thenReturn(Optional.of(existing));

        service.reserve(payment, "OP-123456", OperatorTransactionIdSource.PROVIDER_SUBMISSION, mock(User.class));

        verify(reservationRepository, never()).saveAndFlush(any());
    }

    @Test
    void reserveRefusesAnIdReservedByAnotherPayment() {
        Payment otherPayment = payment(2L);
        OperatorTransactionIdReservation existing = mock(OperatorTransactionIdReservation.class);
        when(existing.getPayment()).thenReturn(otherPayment);

        when(reservationRepository.findByPaymentMethodAndOperatorTransactionId(
                PaymentMethod.MTN_MOBILE_MONEY, "OP-123456")).thenReturn(Optional.of(existing));

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> service.reserve(payment(1L), "OP-123456",
                        OperatorTransactionIdSource.PROVIDER_SUBMISSION, mock(User.class)));

        assertEquals("This transaction ID has already been used.", exception.getMessage());
        verify(reservationRepository, never()).saveAndFlush(any());
    }

    @Test
    void reserveReportsARaceLostOnTheUniqueConstraintAsAlreadyUsed() {
        when(reservationRepository.findByPaymentMethodAndOperatorTransactionId(any(), any()))
                .thenReturn(Optional.empty());
        when(reservationRepository.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("uk_operator_txn_method_id"));

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> service.reserve(payment(1L), "OP-123456",
                        OperatorTransactionIdSource.ADMIN_CORRECTION, mock(User.class)));

        assertEquals("This transaction ID has already been used.", exception.getMessage());
    }

    // ---------------------------------------------------------------- refund payouts (step 4)

    private static OperatorTransactionIdReservation existing(Payment payment, OperatorTransactionIdSource source) {
        OperatorTransactionIdReservation reservation = mock(OperatorTransactionIdReservation.class);
        lenient().when(reservation.getPayment()).thenReturn(payment);
        lenient().when(reservation.getSource()).thenReturn(source);
        return reservation;
    }

    @Test
    void reserveRefundPayoutStoresANewRefundPayoutReservationForThePaymentMethod() {
        Payment payment = payment(1L);
        User admin = mock(User.class);

        when(reservationRepository.findByPaymentMethodAndOperatorTransactionId(
                PaymentMethod.MTN_MOBILE_MONEY, "PAYOUT-1")).thenReturn(Optional.empty());

        service.reserveRefundPayout(payment, "PAYOUT-1", admin);

        ArgumentCaptor<OperatorTransactionIdReservation> saved =
                ArgumentCaptor.forClass(OperatorTransactionIdReservation.class);
        verify(reservationRepository).saveAndFlush(saved.capture());
        assertEquals(OperatorTransactionIdSource.REFUND_PAYOUT, saved.getValue().getSource());
        assertEquals(PaymentMethod.MTN_MOBILE_MONEY, saved.getValue().getPaymentMethod());
        assertSame(admin, saved.getValue().getSubmittedBy());
    }

    @Test
    void reserveRefundPayoutAcceptsOnlyItsOwnRefundPayoutOnARepeat() {
        Payment payment = payment(1L);
        OperatorTransactionIdReservation own = existing(payment, OperatorTransactionIdSource.REFUND_PAYOUT);

        when(reservationRepository.findByPaymentMethodAndOperatorTransactionId(any(), any()))
                .thenReturn(Optional.of(own));

        service.reserveRefundPayout(payment, "PAYOUT-1", mock(User.class));

        verify(reservationRepository, never()).saveAndFlush(any());
    }

    @Test
    void reserveRefundPayoutRefusesThePaymentsOwnReceiptId() {
        Payment payment = payment(1L);
        OperatorTransactionIdReservation receipt = existing(payment, OperatorTransactionIdSource.PROVIDER_SUBMISSION);

        when(reservationRepository.findByPaymentMethodAndOperatorTransactionId(any(), any()))
                .thenReturn(Optional.of(receipt));

        assertThrows(IllegalStateException.class,
                () -> service.reserveRefundPayout(payment, "RECEIPT-1", mock(User.class)));

        verify(reservationRepository, never()).saveAndFlush(any());
    }

    @Test
    void reserveRefundPayoutRefusesAnAdminCorrectionOfTheSamePayment() {
        Payment payment = payment(1L);
        OperatorTransactionIdReservation correction = existing(payment, OperatorTransactionIdSource.ADMIN_CORRECTION);

        when(reservationRepository.findByPaymentMethodAndOperatorTransactionId(any(), any()))
                .thenReturn(Optional.of(correction));

        assertThrows(IllegalStateException.class,
                () -> service.reserveRefundPayout(payment, "CORR-1", mock(User.class)));
    }

    @Test
    void reserveRefundPayoutRefusesAnIdHeldByAnotherPayment() {
        OperatorTransactionIdReservation other = existing(payment(2L), OperatorTransactionIdSource.REFUND_PAYOUT);

        when(reservationRepository.findByPaymentMethodAndOperatorTransactionId(any(), any()))
                .thenReturn(Optional.of(other));

        assertThrows(IllegalStateException.class,
                () -> service.reserveRefundPayout(payment(1L), "PAYOUT-1", mock(User.class)));
    }

    @Test
    void reserveRefundPayoutReportsARaceLostOnTheUniqueConstraintAsAlreadyUsed() {
        when(reservationRepository.findByPaymentMethodAndOperatorTransactionId(any(), any()))
                .thenReturn(Optional.empty());
        when(reservationRepository.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("uk_operator_txn_method_id"));

        assertThrows(IllegalStateException.class,
                () -> service.reserveRefundPayout(payment(1L), "PAYOUT-1", mock(User.class)));
    }
}
