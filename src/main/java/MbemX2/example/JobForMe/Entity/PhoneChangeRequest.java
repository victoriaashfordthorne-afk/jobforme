
package MbemX2.example.JobForMe.Entity;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "phone_change_requests",
        indexes = {
                @Index(name = "idx_phone_change_user", columnList = "user_id"),
                @Index(name = "idx_phone_change_status", columnList = "status")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Schema(description = "Stores requests from users to change their registered phone numbers.")
public class PhoneChangeRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Unique phone change request identifier.",
            example = "1",
            accessMode = Schema.AccessMode.READ_ONLY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @Schema(description = "User requesting the phone number change.")
    private User user;

    @Column(name = "old_phone_number", nullable = false, length = 20)
    @Schema(description = "User's currently registered phone number.",
            example = "+237690123456")
    private String oldPhoneNumber;

    @Column(name = "new_phone_number", nullable = false, length = 20)
    @Schema(description = "New phone number requested by the user.",
            example = "+237677123456")
    private String newPhoneNumber;

    @Column(name = "new_phone_verified", nullable = false)
    @Schema(description = "Indicates whether the new phone number has been OTP verified.",
            example = "false")
    private Boolean newPhoneVerified = false;

    @Column(name = "status", nullable = false, length = 20)
    @Schema(description = "Current status of the phone change request.",
            example = "PENDING")
    private String status = "PENDING";

    @Column(name = "admin_response", length = 1000)
    @Schema(description = "Administrator's explanation for approving or rejecting the request.")
    private String adminResponse;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    @Schema(description = "Administrator who reviewed the request.")
    private User reviewedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Schema(description = "Date and time when the request was created.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime createdAt;

    @Column(name = "reviewed_at")
    @Schema(description = "Date and time when the request was reviewed.",
            accessMode = Schema.AccessMode.READ_ONLY)
    private LocalDateTime reviewedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }


    public static PhoneChangeRequest create(User user, String newPhoneNumber) {

        if (user == null) {
            throw new IllegalArgumentException("User is required.");
        }

        if (newPhoneNumber == null || newPhoneNumber.isBlank()) {
            throw new IllegalArgumentException("New phone number is required.");
        }

        if (newPhoneNumber.equals(user.getPhoneNumber())) {
            throw new IllegalArgumentException(
                    "New phone number must be different from the current number."
            );
        }

        PhoneChangeRequest request = new PhoneChangeRequest();
        request.user = user;
        request.oldPhoneNumber = user.getPhoneNumber();
        request.newPhoneNumber = newPhoneNumber.trim();
        request.newPhoneVerified = false;
        request.status = "PENDING";

        return request;
    }

    public void markNewPhoneAsVerified() {

        if (!"PENDING".equals(status)) {
            throw new IllegalStateException(
                    "Only pending requests can be verified."
            );
        }

        newPhoneVerified = true;
    }

    public void approve(User admin, String response) {

        if (!"PENDING".equals(status)) {
            throw new IllegalStateException(
                    "This request has already been reviewed."
            );
        }

        if (!Boolean.TRUE.equals(newPhoneVerified)) {
            throw new IllegalStateException(
                    "The new phone number must be verified first."
            );
        }

        if (admin == null) {
            throw new IllegalArgumentException("Administrator is required.");
        }

        status = "APPROVED";
        reviewedBy = admin;
        adminResponse = response;
        reviewedAt = LocalDateTime.now();
    }

    public void reject(User admin, String response) {

        if (!"PENDING".equals(status)) {
            throw new IllegalStateException(
                    "This request has already been reviewed."
            );
        }

        if (admin == null) {
            throw new IllegalArgumentException("Administrator is required.");
        }

        status = "REJECTED";
        reviewedBy = admin;
        adminResponse = response;
        reviewedAt = LocalDateTime.now();
    }

}

