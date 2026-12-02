package MbemX2.example.JobForMe.Entity;

import MbemX2.example.JobForMe.enums.PaymentMethod;
import MbemX2.example.JobForMe.enums.PaymentStatus;
import MbemX2.example.JobForMe.enums.RefundStatus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/** Every allowed and refused refund transition. */
class RefundRequestTest {

    private final User admin = mock(User.class);
    private Payment payment;
    private RefundRequest refund;

    @BeforeEach
    void setUp() {
        payment = Payment.create(mock(ProviderProfile.class), PaymentMethod.ORANGE_MONEY,
                new BigDecimal("3000.00"), 6, "JF-REFUND22", "+237690000000");
        payment.confirm(admin, null);
        refund = RefundRequest.create(payment.getProviderProfile(), payment, "Mistake.");
    }

    private void complete() {
        refund.complete(admin, "OP-PAYOUT-1", new BigDecimal("3000.00"), "XAF", " Sent. ");
    }

    // ---------------------------------------------------------------- approve / reject

    @Test
    void approveRecordsTheReasonTheAdministratorAndTheTime() {
        refund.approve(admin, "  Verified.  ");

        assertEquals(RefundStatus.APPROVED, refund.getRefundStatus());
        assertEquals("Verified.", refund.getAdminResponse());
        assertSame(admin, refund.getReviewedBy());
        assertNotNull(refund.getReviewedAt());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void approveAndRejectRequireAReason(String reason) {
        assertThrows(IllegalArgumentException.class, () -> refund.approve(admin, reason));
        assertThrows(IllegalArgumentException.class, () -> refund.reject(admin, reason));
        assertEquals(RefundStatus.PENDING, refund.getRefundStatus());
    }

    @Test
    void rejectRecordsTheReasonTheAdministratorAndTheTime() {
        refund.reject(admin, "Not eligible.");

        assertEquals(RefundStatus.REJECTED, refund.getRefundStatus());
        assertEquals("Not eligible.", refund.getAdminResponse());
        assertSame(admin, refund.getReviewedBy());
    }

    @Test
    void onlyPendingRequestsCanBeApprovedOrRejected() {
        refund.approve(admin, "Verified.");

        assertThrows(IllegalStateException.class, () -> refund.approve(admin, "Again."));
        assertThrows(IllegalStateException.class, () -> refund.reject(admin, "Changed my mind."));
        assertEquals(RefundStatus.APPROVED, refund.getRefundStatus());
    }

    // ---------------------------------------------------------------- cancel

    @Test
    void cancelAnApprovedRefundIsDistinctFromRejection() {
        refund.approve(admin, "Verified.");

        refund.cancel(admin, "Could not be sent.");

        assertEquals(RefundStatus.CANCELLED, refund.getRefundStatus());
        assertEquals("Could not be sent.", refund.getCancellationReason());
        assertEquals("Verified.", refund.getAdminResponse());
        assertSame(admin, refund.getCancelledBy());
        assertNotNull(refund.getCancelledAt());
        assertEquals(PaymentStatus.SUCCESSFUL, payment.getPaymentStatus());
    }

    @Test
    void cancelRequiresAReason() {
        refund.approve(admin, "Verified.");

        assertThrows(IllegalArgumentException.class, () -> refund.cancel(admin, " "));
        assertEquals(RefundStatus.APPROVED, refund.getRefundStatus());
    }

    @Test
    void pendingRejectedCancelledAndCompletedRefundsCannotBeCancelled() {
        assertThrows(IllegalStateException.class, () -> refund.cancel(admin, "Pending."));

        RefundRequest rejected = RefundRequest.create(payment.getProviderProfile(), payment, "x");
        rejected.reject(admin, "No.");
        assertThrows(IllegalStateException.class, () -> rejected.cancel(admin, "Rejected."));

        refund.approve(admin, "Verified.");
        refund.cancel(admin, "Once.");
        assertThrows(IllegalStateException.class, () -> refund.cancel(admin, "Twice."));

        RefundRequest completed = RefundRequest.create(payment.getProviderProfile(), payment, "y");
        completed.approve(admin, "Verified.");
        completed.complete(admin, "OP-PAYOUT-9", new BigDecimal("3000"), "XAF", null);
        assertThrows(IllegalStateException.class, () -> completed.cancel(admin, "Too late."));
        assertEquals(RefundStatus.COMPLETED, completed.getRefundStatus());
    }

    // ---------------------------------------------------------------- complete

    @Test
    void completeRecordsTheMoneySentBackAndMarksThePaymentRefunded() {
        refund.approve(admin, "Verified.");
        LocalDateTime approvedAt = refund.getReviewedAt();

        complete();

        assertEquals(RefundStatus.COMPLETED, refund.getRefundStatus());
        assertEquals("OP-PAYOUT-1", refund.getRefundOperatorTransactionId());
        assertEquals("XAF", refund.getRefundedCurrency());
        assertEquals("Sent.", refund.getCompletionNote());
        assertSame(admin, refund.getCompletedBy());
        assertNotNull(refund.getCompletedAt());
        assertEquals(approvedAt, refund.getReviewedAt(), "completion must not overwrite the approval time");
        assertEquals(PaymentStatus.REFUNDED, payment.getPaymentStatus());
        assertNotNull(payment.getRefundedAt());
    }

    @Test
    void onlyApprovedRefundsCanBeCompleted() {
        assertThrows(IllegalStateException.class, this::complete);

        refund.reject(admin, "No.");
        assertThrows(IllegalStateException.class, this::complete);
        assertEquals(PaymentStatus.SUCCESSFUL, payment.getPaymentStatus());
    }

    @Test
    void matchesCompletionComparesPayoutIdAmountByValueAndCurrency() {
        refund.approve(admin, "Verified.");
        complete();

        assertTrue(refund.matchesCompletion("OP-PAYOUT-1", new BigDecimal("3000"), "XAF"));
        assertFalse(refund.matchesCompletion("OP-PAYOUT-2", new BigDecimal("3000"), "XAF"));
        assertFalse(refund.matchesCompletion("OP-PAYOUT-1", new BigDecimal("2999.99"), "XAF"));
        assertFalse(refund.matchesCompletion("OP-PAYOUT-1", new BigDecimal("3000"), "EUR"));
    }

    @Test
    void aRefundWithoutRecordedCompletionNeverMatches() {
        assertFalse(refund.matchesCompletion("OP-PAYOUT-1", new BigDecimal("3000"), "XAF"));
    }
}
