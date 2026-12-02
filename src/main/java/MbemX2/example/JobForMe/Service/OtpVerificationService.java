
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.OTP.OtpRequestDto;
import MbemX2.example.JobForMe.Dto.OTP.OtpSendResponseDto;
import MbemX2.example.JobForMe.Dto.OTP.OtpVerificationRequestDto;
import MbemX2.example.JobForMe.Dto.User.UserResponseDto;

import MbemX2.example.JobForMe.Entity.OtpVerification;

import MbemX2.example.JobForMe.Repository.OtpVerificationRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;

import MbemX2.example.JobForMe.enums.OtpPurpose;
import MbemX2.example.JobForMe.enums.OtpStatus;

import MbemX2.example.JobForMe.exception.ServiceUnavailableException;
import MbemX2.example.JobForMe.exception.TooManyRequestsException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class OtpVerificationService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final OtpVerificationRepository otpVerificationRepository;
    private final UserRepository userRepository;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final ObjectProvider<SmsService> smsServiceProvider;

    /**
     * Generates and sends a new OTP.
     */
    public OtpSendResponseDto sendOtp(OtpRequestDto request) {

        String phoneNumber = request.phoneNumber().trim();
        OtpPurpose purpose = request.otpPurpose();

        if (purpose == null) {
            throw new IllegalArgumentException("OTP purpose is required.");
        }

        if (purpose == OtpPurpose.REGISTRATION
                && userRepository.existsByPhoneNumber(phoneNumber)) {
            throw new IllegalArgumentException(
                    "An account already exists with this phone number."
            );
        }

        if (purpose == OtpPurpose.LOGIN
                && !userRepository.existsByPhoneNumber(phoneNumber)) {
            throw new IllegalArgumentException(
                    "No account exists with this phone number."
            );
        }

        List<OtpVerification> previousOtps =
                otpVerificationRepository
                        .findByPhoneNumberAndOtpPurposeOrderByCreatedAtDesc(
                                phoneNumber, purpose
                        );

        if (!previousOtps.isEmpty()) {

            OtpVerification latestOtp = previousOtps.get(0);

            if (latestOtp.isCurrentlyBlocked()) {
                throw new TooManyRequestsException(
                        "OTP requests are temporarily blocked. Please try again later."
                );
            }

            if (!latestOtp.canResend()) {
                throw new TooManyRequestsException(
                        "Please wait 60 seconds before requesting another OTP."
                );
            }
        }

        // Generate a secure six-digit OTP.
        String plainOtp = String.format(
                "%06d",
                SECURE_RANDOM.nextInt(1_000_000)
        );

        // Store only the BCrypt hash.
        String hashedOtp = passwordEncoder.encode(plainOtp);

        OtpVerification newOtp = OtpVerification.create(
                phoneNumber,
                hashedOtp,
                purpose
        );

        String message = "Your JobForMe verification code is "
                + plainOtp
                + ". It expires in 10 minutes.";

        SmsService smsService = smsServiceProvider.getIfAvailable();

        if (smsService == null) {
            throw new ServiceUnavailableException(
                    "SMS provider is not configured."
            );
        }

        // Send the OTP before saving it: if delivery fails, nothing is stored and the client is
        // told the truth (503) instead of a false "OTP sent".
        try {
            smsService.sendSms(phoneNumber, message);
        } catch (ServiceUnavailableException e) {
            throw e;
        } catch (RuntimeException e) {
            log.error("SMS delivery failed for an OTP ({}): {}", purpose, e.getMessage());
            throw new ServiceUnavailableException(
                    "The verification SMS could not be sent. Please try again later."
            );
        }

        // Expire previous pending OTPs.
        for (OtpVerification previousOtp : previousOtps) {
            if (previousOtp.getOtpStatus() == OtpStatus.PENDING) {
                previousOtp.markAsExpired();
            }
        }

        otpVerificationRepository.saveAll(previousOtps);

        OtpVerification savedOtp =
                otpVerificationRepository.save(newOtp);

        return new OtpSendResponseDto(
                true,
                "OTP sent successfully.",
                savedOtp.getLastSentAt().plusSeconds(60),
                savedOtp.getExpiresAt()
        );
    }

    /**
     * Verifies a submitted OTP.
     *
     * REQUIRES_NEW ensures failed attempts are committed
     * even when the calling authentication operation fails.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean verifyOtp(OtpVerificationRequestDto request) {

        String phoneNumber = request.phoneNumber().trim();
        String submittedOtp = request.otpCode().trim();

        OtpVerification otp = otpVerificationRepository
                .findTopByPhoneNumberAndOtpPurposeAndOtpStatusOrderByCreatedAtDesc(
                        phoneNumber,
                        request.otpPurpose(),
                        OtpStatus.PENDING
                )
                .orElse(null);

        if (otp == null) {
            return false;
        }

        if (otp.isCurrentlyBlocked()) {
            return false;
        }

        if (otp.isExpired()) {
            otp.markAsExpired();
            otpVerificationRepository.save(otp);
            return false;
        }

        // Compare the submitted code with the stored BCrypt hash.
        if (!passwordEncoder.matches(
                submittedOtp,
                otp.getOtpCode()
        )) {

            // Record the failed attempt.
            otp.recordFailedAttempt();

            otpVerificationRepository.save(otp);

            return false;
        }

        // Mark the OTP as verified.
        otp.markAsVerified();

        otpVerificationRepository.save(otp);

        return true;
    }

    /**
     * Registers a user after successful OTP verification.
     *
     * The passwordHash parameter must already contain
     * a BCrypt hash. Never pass the raw password here.
     */
    public UserResponseDto registerAfterVerification(
            String fullName,
            String phoneNumber,
            String email,
            String passwordHash
    ) {

        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException(
                    "A password hash is required."
            );
        }

        OtpVerification otp = getFreshVerifiedOtp(
                phoneNumber,
                OtpPurpose.REGISTRATION
        );

        UserResponseDto response = userService.registerVerifiedUser(
                fullName,
                phoneNumber,
                email,
                passwordHash
        );

        // Consume the OTP after successful account creation.
        otp.markAsConsumed();

        otpVerificationRepository.save(otp);

        return response;
    }

    /**
     * Consumes a verified OTP after successful verification.
     */
    public void consumeVerifiedOtp(
            String phoneNumber,
            OtpPurpose purpose
    ) {

        OtpVerification otp = getFreshVerifiedOtp(
                phoneNumber,
                purpose
        );

        otp.markAsConsumed();

        otpVerificationRepository.save(otp);
    }

    /**
     * Retrieves a recently verified OTP that has not been consumed.
     */
    private OtpVerification getFreshVerifiedOtp(
            String phoneNumber,
            OtpPurpose purpose
    ) {

        OtpVerification otp = otpVerificationRepository
                .findTopByPhoneNumberAndOtpPurposeAndOtpStatusOrderByCreatedAtDesc(
                        phoneNumber.trim(),
                        purpose,
                        OtpStatus.VERIFIED
                )
                .filter(verification ->
                        verification.getVerifiedAt() != null)
                .filter(verification ->
                        !verification.isExpired())
                .filter(verification -> {

                    LocalDateTime verifiedAt =
                            verification.getVerifiedAt();

                    LocalDateTime now = LocalDateTime.now();

                    return !verifiedAt.isBefore(now.minusMinutes(10))
                            && !verifiedAt.isAfter(now);
                })
                .orElseThrow(() -> new IllegalStateException(
                        "A recent, unused OTP verification is required."
                ));

        return otp;
    }

    /**
     * Retrieves the latest pending OTP expiration time.
     */
    @Transactional(readOnly = true)
    public LocalDateTime getLatestOtpExpiry(
            String phoneNumber,
            OtpPurpose purpose
    ) {

        return otpVerificationRepository
                .findTopByPhoneNumberAndOtpPurposeAndOtpStatusOrderByCreatedAtDesc(
                        phoneNumber,
                        purpose,
                        OtpStatus.PENDING
                )
                .map(OtpVerification::getExpiresAt)
                .orElse(null);
    }
}
