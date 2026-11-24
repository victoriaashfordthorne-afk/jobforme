package MbemX2.example.JobForMe.Entity;

import MbemX2.example.JobForMe.enums.OtpPurpose;
import MbemX2.example.JobForMe.exception.TooManyRequestsException;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * OTP rate limits raised by the entity are reported as {@link TooManyRequestsException}
 * (HTTP 429), with their existing messages.
 */
class OtpVerificationRateLimitTest {

    private static OtpVerification otp() {
        return OtpVerification.create("+237690000001", "hashed-code", OtpPurpose.REGISTRATION);
    }

    @Test
    void failedAttemptWhileBlockedIsARateLimit() {
        OtpVerification otp = otp();
        ReflectionTestUtils.setField(otp, "blockedUntil", LocalDateTime.now().plusMinutes(5));

        TooManyRequestsException exception =
                assertThrows(TooManyRequestsException.class, otp::recordFailedAttempt);

        assertEquals("OTP verification is temporarily blocked.", exception.getMessage());
    }

    @Test
    void verifyingWhileBlockedIsARateLimit() {
        OtpVerification otp = otp();
        ReflectionTestUtils.setField(otp, "blockedUntil", LocalDateTime.now().plusMinutes(5));

        TooManyRequestsException exception =
                assertThrows(TooManyRequestsException.class, otp::markAsVerified);

        assertEquals("OTP verification is temporarily blocked.", exception.getMessage());
    }

    @Test
    void resendingTooSoonIsARateLimit() {
        OtpVerification otp = otp(); // just sent, so the 60-second delay applies

        TooManyRequestsException exception =
                assertThrows(TooManyRequestsException.class, () -> otp.resend("new-hashed-code"));

        assertEquals("Please wait before requesting another OTP.", exception.getMessage());
    }

    @Test
    void resendingWhileBlockedIsARateLimit() {
        OtpVerification otp = otp();
        ReflectionTestUtils.setField(otp, "lastSentAt", LocalDateTime.now().minusMinutes(5));
        ReflectionTestUtils.setField(otp, "blockedUntil", LocalDateTime.now().plusMinutes(5));

        TooManyRequestsException exception =
                assertThrows(TooManyRequestsException.class, () -> otp.resend("new-hashed-code"));

        assertEquals("OTP verification is temporarily blocked.", exception.getMessage());
    }
}
