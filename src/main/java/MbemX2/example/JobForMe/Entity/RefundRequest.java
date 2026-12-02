
package MbemX2.example.JobForMe.Entity;

import MbemX2.example.JobForMe.enums.RefundStatus;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * A provider's request to get the money of a payment back.
 *
 * <p>Lifecycle: PENDING → APPROVED or REJECTED; APPROVED → COMPLETED or CANCELLED.
 * Approval is only a decision: credits are reversed when an administrator records that the
 * money was actually sent back (COMPLETED). One request per payment, ever.</p>
 */
@Entity
@Table(
        name = "refund_requests",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_refund_requests_payment", columnNames = "payment_id")
        },
        indexes = {
                @Index(name = "idx_refund_requests_status", columnList = "refund_status"),
                @Index(name = "idx_refund_requests_provider_created", columnList = "provider_profile_id, created_at DESC")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Schema(description = "Represents a provider's request for a payment refund.")
public class RefundRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false)
    private Payment payment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "provider_profile_id", nullable = false)
    private ProviderProfile providerProfile;

    @Column(name = "reason", nullable = false, length = 1000)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(name = "refund_status", nullable = false, length = 20)
    private RefundStatus refundStatus = RefundStatus.PENDING;

    /** Reason given by the administrator for approving or rejecting. */
    @Column(name = "admin_response", length = 1000)
    private String adminResponse;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** When the request was approved or rejected (not changed by completion or cancellation). */
    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by", foreignKey = @ForeignKey(name = "fk_refund_requests_reviewed_by"))
    private User reviewedBy;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cancelled_by", foreignKey = @ForeignKey(name = "fk_refund_requests_cancelled_by"))
    private User cancelledBy;

    @Column(name = "cancellation_reason", length = 1000)
    private String cancellationReason;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "completed_by", foreignKey = @ForeignKey(name = "fk_refund_requests_completed_by"))
    private User completedBy;

    /** Operator (MTN or Orange) transaction ID of the money sent back, normalised. */
    @Column(name = "refund_operator_transaction_id", length = 100)
    private String refundOperatorTransactionId;

    @Column(name = "refunded_amount", precision = 12, scale = 2)
    private BigDecimal refundedAmount;

    /** Currency the administrator attested for the refund (always XAF, the platform currency). */
    @Column(name = "refunded_currency", length = 3)
    private String refundedCurrency;

    @Column(name = "completion_note", length = 1000)
    private String completionNote;

    // Factory method
    public static RefundRequest create(
            ProviderProfile providerProfile,
            Payment payment,
            String reason
    ) {

        if (providerProfile == null) {
            throw new IllegalArgumentException(
                    "Provider profile is required."
            );
        }

        if (payment == null) {
            throw new IllegalArgumentException(
                    "Payment is required."
            );
        }

        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException(
                    "Refund reason is required."
            );
        }

        RefundRequest refundRequest = new RefundRequest();

        refundRequest.providerProfile = providerProfile;
        refundRequest.payment = payment;
        refundRequest.reason = reason.trim();
        refundRequest.refundStatus = RefundStatus.PENDING;

        return refundRequest;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    /** PENDING → APPROVED. A decision only: no money or credits move. */
    public void approve(User administrator, String reason) {

        if (refundStatus != RefundStatus.PENDING) {
            throw new IllegalStateException(
                    "Only pending refund requests can be approved."
            );
        }

        // Validate before changing any state.
        this.adminResponse = requireReason(reason, "A reason for approving the refund is required.");
        this.refundStatus = RefundStatus.APPROVED;
        this.reviewedBy = administrator;
        this.reviewedAt = LocalDateTime.now();
    }

    /** PENDING → REJECTED. */
    public void reject(User administrator, String reason) {

        if (refundStatus != RefundStatus.PENDING) {
            throw new IllegalStateException(
                    "Only pending refund requests can be rejected."
            );
        }

        this.adminResponse = requireReason(reason, "A reason for rejecting the refund is required.");
        this.refundStatus = RefundStatus.REJECTED;
        this.reviewedBy = administrator;
        this.reviewedAt = LocalDateTime.now();
    }

    /** APPROVED → CANCELLED, before any money was sent. Completed refunds cannot be cancelled. */
    public void cancel(User administrator, String reason) {

        if (refundStatus != RefundStatus.APPROVED) {
            throw new IllegalStateException(
                    refundStatus == RefundStatus.PENDING
                            ? "A pending refund request cannot be cancelled; reject it instead."
                            : "Only approved refunds can be cancelled."
            );
        }

        this.cancellationReason = requireReason(reason, "A reason for cancelling the refund is required.");
        this.refundStatus = RefundStatus.CANCELLED;
        this.cancelledBy = administrator;
        this.cancelledAt = LocalDateTime.now();
    }

    /**
     * APPROVED → COMPLETED: the administrator records that the money was actually sent back.
     * Marks the payment REFUNDED. The caller reverses the credits in the same transaction.
     */
    public void complete(
            User administrator,
            String normalisedRefundOperatorTransactionId,
            BigDecimal amountRefunded,
            String currency,
            String note) {

        if (refundStatus != RefundStatus.APPROVED) {
            throw new IllegalStateException(
                    "Only approved refunds can be completed."
            );
        }

        if (administrator == null
                || normalisedRefundOperatorTransactionId == null || normalisedRefundOperatorTransactionId.isBlank()
                || amountRefunded == null || currency == null || currency.isBlank()) {
            throw new IllegalArgumentException(
                    "The administrator, operator transaction ID, amount and currency are required."
            );
        }

        payment.markAsRefunded();

        this.refundStatus = RefundStatus.COMPLETED;
        this.completedBy = administrator;
        this.completedAt = LocalDateTime.now();
        this.refundOperatorTransactionId = normalisedRefundOperatorTransactionId;
        this.refundedAmount = amountRefunded;
        this.refundedCurrency = currency;
        this.completionNote = note == null || note.isBlank() ? null : note.trim();
    }

    /**
     * True when this refund is COMPLETED with exactly these details (the note is not compared).
     * A refund completed before step 4 has no recorded details and never matches.
     */
    public boolean matchesCompletion(
            String normalisedRefundOperatorTransactionId,
            BigDecimal amountRefunded,
            String currency) {

        return refundStatus == RefundStatus.COMPLETED
                && refundOperatorTransactionId != null
                && refundOperatorTransactionId.equals(normalisedRefundOperatorTransactionId)
                && refundedAmount != null && amountRefunded != null
                && refundedAmount.compareTo(amountRefunded) == 0
                && refundedCurrency != null && refundedCurrency.equals(currency);
    }

    private static String requireReason(String reason, String message) {

        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException(message);
        }

        return reason.trim();
    }
}
