
package MbemX2.example.JobForMe.Entity;

import MbemX2.example.JobForMe.enums.OtpPurpose;
import MbemX2.example.JobForMe.enums.OtpStatus;
import MbemX2.example.JobForMe.exception.TooManyRequestsException;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "otp_verifications")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Schema(description = "Stores OTP verification information for user authentication.")
public class OtpVerification {

    private static final int MAX_ATTEMPTS = 3;
    private static final int OTP_VALIDITY_MINUTES = 10;
    private static final int BLOCK_DURATION_MINUTES = 15;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Unique OTP verification identifier.",
            example = "1",
            accessMode = Schema.AccessMode.READ_ONLY)
    private Long id;

    @Column(name = "phone_number", nullable = false, length = 20)
    private String phoneNumber;

    @Column(name = "otp_code", nullable = false, length = 255)
    @Schema(description = "Hashed OTP code. The plain OTP must never be stored.",
            accessMode = Schema.AccessMode.WRITE_ONLY)
    private String otpCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "otp_purpose", nullable = false, length = 30)
    private OtpPurpose otpPurpose;

    @Enumerated(EnumType.STRING)
    @Column(name = "otp_status", nullable = false, length = 20)
    private OtpStatus otpStatus = OtpStatus.PENDING;

    @Column(name = "attempt_count", nullable = false)
    private Integer attemptCount = 0;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "blocked_until")
    private LocalDateTime blockedUntil;

    @Column(name = "last_sent_at", nullable = false)
    private LocalDateTime lastSentAt;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public static OtpVerification create(
            String phoneNumber,
            String hashedOtpCode,
            OtpPurpose otpPurpose
    ) {
        if (phoneNumber == null || phoneNumber.isBlank()) {
            throw new IllegalArgumentException("Phone number is required.");
        }

        if (hashedOtpCode == null || hashedOtpCode.isBlank()) {
            throw new IllegalArgumentException("Hashed OTP code is required.");
        }

        if (otpPurpose == null) {
            throw new IllegalArgumentException("OTP purpose is required.");
        }

        OtpVerification otp = new OtpVerification();

        otp.phoneNumber = phoneNumber.trim();
        otp.otpCode = hashedOtpCode;
        otp.otpPurpose = otpPurpose;
        otp.otpStatus = OtpStatus.PENDING;
        otp.attemptCount = 0;
        otp.lastSentAt = LocalDateTime.now();
        otp.expiresAt = LocalDateTime.now().plusMinutes(OTP_VALIDITY_MINUTES);

        return otp;
    }

    public boolean isExpired() {
        return expiresAt == null
                || !LocalDateTime.now().isBefore(expiresAt);
    }

    public boolean isCurrentlyBlocked() {
        return blockedUntil != null
                && LocalDateTime.now().isBefore(blockedUntil);
    }

    public boolean canResend() {
        return lastSentAt == null
                || !LocalDateTime.now().isBefore(lastSentAt.plusSeconds(60));
    }

    public void recordFailedAttempt() {
        if (otpStatus != OtpStatus.PENDING) {
            throw new IllegalStateException(
                    "This OTP is not pending verification."
            );
        }

        if (isCurrentlyBlocked()) {
            throw new TooManyRequestsException(
                    "OTP verification is temporarily blocked."
            );
        }

        attemptCount++;

        if (attemptCount >= MAX_ATTEMPTS) {
            otpStatus = OtpStatus.BLOCKED;
            blockedUntil = LocalDateTime.now()
                    .plusMinutes(BLOCK_DURATION_MINUTES);
        }
    }

    public void markAsVerified() {
        if (otpStatus != OtpStatus.PENDING) {
            throw new IllegalStateException(
                    "This OTP is not pending verification."
            );
        }

        if (isExpired()) {
            otpStatus = OtpStatus.EXPIRED;
            throw new IllegalStateException("OTP has expired.");
        }

        if (isCurrentlyBlocked()) {
            throw new TooManyRequestsException(
                    "OTP verification is temporarily blocked."
            );
        }

        otpStatus = OtpStatus.VERIFIED;
        verifiedAt = LocalDateTime.now();
    }

    /**
     * Marks a successfully verified OTP as used.
     * A consumed OTP cannot be used again.
     */
    public void markAsConsumed() {
        if (otpStatus != OtpStatus.VERIFIED) {
            throw new IllegalStateException(
                    "Only a verified OTP can be consumed."
            );
        }

        otpStatus = OtpStatus.CONSUMED;
    }

    public void markAsExpired() {
        if (otpStatus == OtpStatus.PENDING) {
            otpStatus = OtpStatus.EXPIRED;
        }
    }

    public void resend(String newHashedOtpCode) {
        if (newHashedOtpCode == null || newHashedOtpCode.isBlank()) {
            throw new IllegalArgumentException(
                    "Hashed OTP code is required."
            );
        }

        if (!canResend()) {
            throw new TooManyRequestsException(
                    "Please wait before requesting another OTP."
            );
        }

        if (isCurrentlyBlocked()) {
            throw new TooManyRequestsException(
                    "OTP verification is temporarily blocked."
            );
        }

        if (otpStatus == OtpStatus.CONSUMED) {
            throw new IllegalStateException(
                    "A consumed OTP cannot be reused."
            );
        }

        otpCode = newHashedOtpCode;
        otpStatus = OtpStatus.PENDING;
        attemptCount = 0;
        blockedUntil = null;
        verifiedAt = null;
        lastSentAt = LocalDateTime.now();
        expiresAt = LocalDateTime.now()
                .plusMinutes(OTP_VALIDITY_MINUTES);
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
