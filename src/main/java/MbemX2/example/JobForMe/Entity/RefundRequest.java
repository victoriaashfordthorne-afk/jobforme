
package MbemX2.example.JobForMe.Entity;

import MbemX2.example.JobForMe.enums.RefundStatus;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "refund_requests")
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

    @Column(name = "admin_response", length = 1000)
    private String adminResponse;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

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

    public void approve(String adminResponse) {

        if (refundStatus != RefundStatus.PENDING) {
            throw new IllegalStateException(
                    "Only pending refund requests can be approved."
            );
        }

        this.refundStatus = RefundStatus.APPROVED;
        this.adminResponse = adminResponse != null
                ? adminResponse.trim()
                : null;
        this.reviewedAt = LocalDateTime.now();
    }

    public void reject(String adminResponse) {

        if (refundStatus != RefundStatus.PENDING) {
            throw new IllegalStateException(
                    "Only pending refund requests can be rejected."
            );
        }

        if (adminResponse == null || adminResponse.isBlank()) {
            throw new IllegalArgumentException(
                    "A reason for rejecting the refund is required."
            );
        }

        this.refundStatus = RefundStatus.REJECTED;
        this.adminResponse = adminResponse.trim();
        this.reviewedAt = LocalDateTime.now();
    }


    public void markAsCompleted() {

        if (refundStatus != RefundStatus.APPROVED) {
            throw new IllegalStateException(
                    "Only approved refunds can be marked as completed."
            );
        }

        payment.markAsRefunded();

        this.refundStatus = RefundStatus.COMPLETED;
        this.reviewedAt = LocalDateTime.now();
    }

}
