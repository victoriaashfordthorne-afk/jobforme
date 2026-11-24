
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
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Schema(description = "Records a provider's payment for purchasing credits.")
public class Payment {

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

    public void markAsRefunded() {

        if (paymentStatus != PaymentStatus.SUCCESSFUL) {
            throw new IllegalStateException(
                    "Only successful payments can be refunded."
            );
        }

        this.paymentStatus = PaymentStatus.REFUNDED;
    }


    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}

