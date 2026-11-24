package MbemX2.example.JobForMe.Entity;

import MbemX2.example.JobForMe.enums.OperatorTransactionIdSource;
import MbemX2.example.JobForMe.enums.PaymentMethod;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Permanent reservation of an operator (MTN Mobile Money or Orange Money) transaction ID.
 *
 * <p>Every ID a provider submits and every ID an administrator enters as a correction is
 * recorded here and stays reserved for that payment forever, whatever happens to the payment
 * afterwards (rejected, corrected, refunded). Rows are only ever inserted: there is no update
 * method, no delete in the code, and the foreign keys have no cascade.</p>
 */
@Entity
@Table(
        name = "payment_operator_transaction_ids",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_operator_txn_method_id",
                        columnNames = {"payment_method", "operator_transaction_id"}
                )
        },
        indexes = {
                @Index(name = "idx_operator_txn_payment", columnList = "payment_id")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Schema(description = "Permanent reservation of an operator transaction ID for one payment.")
public class OperatorTransactionIdReservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 30)
    private PaymentMethod paymentMethod;

    @Column(name = "operator_transaction_id", nullable = false, length = 100)
    private String operatorTransactionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 30)
    private OperatorTransactionIdSource source;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_operator_txn_payment"))
    private Payment payment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submitted_by", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_operator_txn_submitted_by"))
    private User submittedBy;

    public static OperatorTransactionIdReservation create(
            Payment payment,
            String normalisedOperatorTransactionId,
            OperatorTransactionIdSource source,
            User submittedBy) {

        if (payment == null || submittedBy == null || source == null) {
            throw new IllegalArgumentException("Payment, source and submitter are required.");
        }

        if (normalisedOperatorTransactionId == null || normalisedOperatorTransactionId.isBlank()) {
            throw new IllegalArgumentException("Operator transaction ID is required.");
        }

        OperatorTransactionIdReservation reservation = new OperatorTransactionIdReservation();

        reservation.payment = payment;
        reservation.paymentMethod = payment.getPaymentMethod();
        reservation.operatorTransactionId = normalisedOperatorTransactionId;
        reservation.source = source;
        reservation.submittedBy = submittedBy;

        return reservation;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
