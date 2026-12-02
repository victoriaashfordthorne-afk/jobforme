
package MbemX2.example.JobForMe.Entity;

import MbemX2.example.JobForMe.enums.TransactionType;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "credit_transactions",
        uniqueConstraints = {
                // At most one CREDIT_PURCHASE (and later one REFUND) per payment, enforced by the
                // database even if two confirmations ran at the same time.
                @UniqueConstraint(
                        name = "uk_credit_transactions_payment_type",
                        columnNames = {"payment_id", "transaction_type"}
                ),
                // At most one JOB_APPLICATION debit and one REFUND per application.
                @UniqueConstraint(
                        name = "uk_credit_transactions_application_type",
                        columnNames = {"job_application_id", "transaction_type"}
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Schema(description = "Stores an immutable record of every credit transaction.")
public class CreditTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Unique transaction identifier.",
            example = "1",
            accessMode = Schema.AccessMode.READ_ONLY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "provider_profile_id", nullable = false)
    @Schema(description = "Provider whose credit balance was affected.")
    private ProviderProfile providerProfile;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 30)
    @Schema(description = "Reason for the credit transaction.",
            example = "CREDIT_PURCHASE")
    private TransactionType transactionType;

    @Column(name = "credit_amount", nullable = false)
    @Schema(description = "Number of credits added or deducted.",
            example = "5")
    private Integer creditAmount;

    @Column(name = "balance_after", nullable = false)
    @Schema(description = "Provider's credit balance after this transaction.",
            example = "10",
            accessMode = Schema.AccessMode.READ_ONLY)
    private Integer balanceAfter;

    @Column(length = 500)
    @Schema(description = "Additional explanation of the transaction.",
            example = "Five free credits awarded after profile completion.")
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Schema(description = "Date and time of the transaction.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_id", foreignKey = @ForeignKey(name = "fk_credit_transactions_payment"))
    @Schema(hidden = true)
    private Payment payment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_application_id",
            foreignKey = @ForeignKey(name = "fk_credit_transactions_job_application"))
    @Schema(hidden = true)
    private JobApplication jobApplication;

    /**
     * Records a credit movement caused by a job application (the debit when applying, or the
     * refund when the job is removed), linked to that application.
     */
    public static CreditTransaction createForApplication(
            ProviderProfile providerProfile,
            JobApplication jobApplication,
            TransactionType transactionType,
            Integer creditAmount,
            Integer balanceAfter,
            String description) {

        if (jobApplication == null) {
            throw new IllegalArgumentException("Job application is required.");
        }

        CreditTransaction transaction = create(
                providerProfile,
                transactionType,
                creditAmount,
                balanceAfter,
                description
        );

        transaction.jobApplication = jobApplication;

        return transaction;
    }

    /**
     * Records the credits added by a confirmed payment, linked to that payment.
     */
    public static CreditTransaction createForPayment(
            ProviderProfile providerProfile,
            Payment payment,
            TransactionType transactionType,
            Integer creditAmount,
            Integer balanceAfter,
            String description) {

        if (payment == null) {
            throw new IllegalArgumentException("Payment is required.");
        }

        CreditTransaction transaction = create(
                providerProfile,
                transactionType,
                creditAmount,
                balanceAfter,
                description
        );

        transaction.payment = payment;

        return transaction;
    }



    /**
     * Creates a credit transaction when a provider applies for a job.
     */
    public static CreditTransaction create(
            ProviderProfile providerProfile,
            TransactionType transactionType,
            Integer creditAmount,
            Integer balanceAfter,
            String description) {

        CreditTransaction transaction = new CreditTransaction();

        transaction.providerProfile = providerProfile;
        transaction.transactionType = transactionType;
        transaction.creditAmount = creditAmount;
        transaction.balanceAfter = balanceAfter;
        transaction.description = description;

        return transaction;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}

