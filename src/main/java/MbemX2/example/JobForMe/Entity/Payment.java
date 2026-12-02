
package MbemX2.example.JobForMe.Entity;

import MbemX2.example.JobForMe.enums.PaymentMethod;
import MbemX2.example.JobForMe.enums.PaymentStatus;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "payments",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_payment_reference",
                        columnNames = "transaction_reference"
                )
        },
        indexes = {
                @Index(name = "idx_payments_provider_created", columnList = "provider_profile_id, created_at DESC"),
                @Index(name = "idx_payments_status", columnList = "payment_status")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Schema(description = "Records a provider's payment for purchasing credits.")
public class Payment {

    /**
     * The platform's only currency. Payments do not store a currency: every amount is in XAF,
     * and refunds are only accepted in XAF.
     */
    public static final String CURRENCY = "XAF";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Unique payment identifier.",
            example = "1",
            accessMode = Schema.AccessMode.READ_ONLY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "provider_profile_id", nullable = false)
    @Schema(description = "Provider who initiated the payment.")
    private ProviderProfile providerProfile;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 30)
    @Schema(description = "Mobile money payment method.",
            example = "MTN_MOBILE_MONEY")
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 20)
    @Schema(description = "Current status of the payment.",
            example = "PENDING")
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    @Column(nullable = false, precision = 12, scale = 2)
    @Schema(description = "Amount paid in XAF.",
            example = "5000.00")
    private BigDecimal amount;

    @Column(name = "credits_to_receive", nullable = false)
    @Schema(description = "Number of credits to add after successful payment.",
            example = "20")
    private Integer creditsToReceive;

    @Column(name = "transaction_reference", nullable = false, length = 150)
    @Schema(description = "Unique payment reference from the payment system.",
            example = "JF-MTN-20261117-001")
    private String transactionReference;

    @Column(name = "payment_phone_number", nullable = false, length = 20)
    @Schema(description = "Mobile Money phone number used for payment.",
            example = "+237690123456")
    private String paymentPhoneNumber;

    @Column(name = "paid_at")
    @Schema(description = "Date and time when payment was confirmed.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime paidAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Schema(description = "Date and time when the payment was initiated.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime createdAt;

    // ------------------------------------------------------------------
    // Manual confirmation (operator receipt and administrator review)
    // ------------------------------------------------------------------

    @Column(name = "operator_transaction_id", length = 100)
    @Schema(description = "Current operator (MTN or Orange) transaction ID for this payment, normalised. "
            + "Every value ever used is also kept in payment_operator_transaction_ids.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private String operatorTransactionId;

    @Column(name = "proof_submitted_at")
    @Schema(description = "When the provider last submitted the operator transaction ID.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime proofSubmittedAt;

    @Column(name = "reviewed_at")
    @Schema(description = "When an administrator confirmed or rejected the payment.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime reviewedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by", foreignKey = @ForeignKey(name = "fk_payments_reviewed_by"))
    @Schema(hidden = true)
    private User reviewedBy;

    @Column(name = "review_note", length = 500)
    @Schema(description = "Rejection reason, or the administrator's note on confirmation.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private String reviewNote;

    @Column(name = "refunded_at")
    @Schema(description = "When the money was actually returned to the provider (refund completed).",
            accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime refundedAt;

    /**
     * Creates a pending payment for purchasing credits.
     */
    public static Payment create(
            ProviderProfile providerProfile,
            PaymentMethod paymentMethod,
            BigDecimal amount,
            Integer creditsToReceive,
            String transactionReference,
            String paymentPhoneNumber
    ) {

        if (providerProfile == null) {
            throw new IllegalArgumentException("Provider profile is required.");
        }

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be greater than zero.");
        }

        if (creditsToReceive == null || creditsToReceive <= 0) {
            throw new IllegalArgumentException("Credits to receive must be greater than zero.");
        }

        if (transactionReference == null || transactionReference.isBlank()) {
            throw new IllegalArgumentException("Transaction reference is required.");
        }

        Payment payment = new Payment();

        payment.providerProfile = providerProfile;
        payment.paymentMethod = paymentMethod;
        payment.amount = amount;
        payment.creditsToReceive = creditsToReceive;
        payment.transactionReference = transactionReference;
        payment.paymentPhoneNumber = paymentPhoneNumber;
        payment.paymentStatus = PaymentStatus.PENDING;

        return payment;
    }

    /**
     * Marks the payment as successfully verified.
     */
    public void markAsSuccessful() {

        if (paymentStatus != PaymentStatus.PENDING) {
            throw new IllegalStateException(
                    "Only pending payments can be marked as successful."
            );
        }

        this.paymentStatus = PaymentStatus.SUCCESSFUL;
        this.paidAt = LocalDateTime.now();
    }

    /**
     * Marks a pending payment as failed.
     */
    public void markAsFailed() {

        if (paymentStatus != PaymentStatus.PENDING) {
            throw new IllegalStateException(
                    "Only pending payments can be marked as failed."
            );
        }

        this.paymentStatus = PaymentStatus.FAILED;
    }

    /**
     * Records the operator transaction ID the provider (or an administrator) gives for this
     * payment. Only allowed while the payment is pending. The value must already be normalised
     * and reserved (see OperatorTransactionIdService).
     */
    public void recordOperatorTransactionId(String normalisedOperatorTransactionId) {

        if (paymentStatus != PaymentStatus.PENDING) {
            throw new IllegalStateException(
                    "The transaction ID can only be changed while the payment is pending."
            );
        }

        if (normalisedOperatorTransactionId == null || normalisedOperatorTransactionId.isBlank()) {
            throw new IllegalArgumentException("Operator transaction ID is required.");
        }

        this.operatorTransactionId = normalisedOperatorTransactionId;
        this.proofSubmittedAt = LocalDateTime.now();
    }

    /**
     * Confirms a pending payment after an administrator verified it with the operator.
     */
    public void confirm(User administrator, String note) {

        markAsSuccessful();

        this.reviewedBy = administrator;
        this.reviewedAt = this.paidAt;
        this.reviewNote = note == null || note.isBlank() ? null : note.trim();
    }

    /**
     * Rejects a pending payment. No credits are added.
     */
    public void reject(User administrator, String reason) {

        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A rejection reason is required.");
        }

        markAsFailed();

        this.reviewedBy = administrator;
        this.reviewedAt = LocalDateTime.now();
        this.reviewNote = reason.trim();
    }

    public void markAsRefunded() {

        if (paymentStatus != PaymentStatus.SUCCESSFUL) {
            throw new IllegalStateException(
                    "Only successful payments can be refunded."
            );
        }

        this.paymentStatus = PaymentStatus.REFUNDED;
        this.refundedAt = LocalDateTime.now();
    }


    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}

