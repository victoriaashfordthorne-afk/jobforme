package MbemX2.example.JobForMe.Entity;

import MbemX2.example.JobForMe.enums.PaymentMethod;
import MbemX2.example.JobForMe.enums.PaymentStatus;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/** State rules of a manual Mobile Money payment. */
class PaymentTest {

    private static Payment pendingPayment() {
        return Payment.create(
                mock(ProviderProfile.class),
                PaymentMethod.MTN_MOBILE_MONEY,
                new BigDecimal("5000.00"),
                10,
                "JF-ABCD2345",
                "+237690000000"
        );
    }

    @Test
    void recordOperatorTransactionIdWhilePendingStoresItAndTheSubmissionTime() {
        Payment payment = pendingPayment();

        payment.recordOperatorTransactionId("OP-123456");

        assertEquals("OP-123456", payment.getOperatorTransactionId());
        assertNotNull(payment.getProofSubmittedAt());
    }

    @Test
    void recordOperatorTransactionIdCanBeCorrectedWhilePending() {
        Payment payment = pendingPayment();

        payment.recordOperatorTransactionId("OP-111111");
        payment.recordOperatorTransactionId("OP-222222");

        assertEquals("OP-222222", payment.getOperatorTransactionId());
    }

    @Test
    void recordOperatorTransactionIdIsRefusedOnceThePaymentIsNotPending() {
        Payment payment = pendingPayment();
        payment.confirm(mock(User.class), null);

        assertThrows(IllegalStateException.class, () -> payment.recordOperatorTransactionId("OP-333333"));
    }

    @Test
    void confirmMarksThePaymentSuccessfulAndRecordsTheReview() {
        Payment payment = pendingPayment();
        User admin = mock(User.class);

        payment.confirm(admin, "  Checked on the statement.  ");

        assertEquals(PaymentStatus.SUCCESSFUL, payment.getPaymentStatus());
        assertNotNull(payment.getPaidAt());
        assertEquals(payment.getPaidAt(), payment.getReviewedAt());
        assertSame(admin, payment.getReviewedBy());
        assertEquals("Checked on the statement.", payment.getReviewNote());
    }

    @Test
    void confirmWithABlankNoteStoresNoNote() {
        Payment payment = pendingPayment();

        payment.confirm(mock(User.class), "   ");

        assertNull(payment.getReviewNote());
    }

    @Test
    void confirmingTwiceIsRefusedByTheEntity() {
        Payment payment = pendingPayment();
        payment.confirm(mock(User.class), null);

        assertThrows(IllegalStateException.class, () -> payment.confirm(mock(User.class), null));
    }

    @Test
    void rejectMarksThePaymentFailedWithTheReason() {
        Payment payment = pendingPayment();
        User admin = mock(User.class);

        payment.reject(admin, "  No matching payment on the statement.  ");

        assertEquals(PaymentStatus.FAILED, payment.getPaymentStatus());
        assertNull(payment.getPaidAt());
        assertNotNull(payment.getReviewedAt());
        assertSame(admin, payment.getReviewedBy());
        assertEquals("No matching payment on the statement.", payment.getReviewNote());
    }

    @Test
    void rejectRequiresAReason() {
        Payment payment = pendingPayment();

        assertThrows(IllegalArgumentException.class, () -> payment.reject(mock(User.class), " "));
        assertEquals(PaymentStatus.PENDING, payment.getPaymentStatus());
    }

    @Test
    void aConfirmedOrRefundedPaymentCannotBeRejected() {
        Payment confirmed = pendingPayment();
        confirmed.confirm(mock(User.class), null);

        assertThrows(IllegalStateException.class, () -> confirmed.reject(mock(User.class), "Too late."));

        Payment refunded = pendingPayment();
        ReflectionTestUtils.setField(refunded, "paymentStatus", PaymentStatus.REFUNDED);

        assertThrows(IllegalStateException.class, () -> refunded.reject(mock(User.class), "Too late."));
    }
}
