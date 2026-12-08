
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.OTP.OtpRequestDto;
import MbemX2.example.JobForMe.Dto.OTP.OtpVerificationRequestDto;
import MbemX2.example.JobForMe.Entity.OtpVerification;
import MbemX2.example.JobForMe.Repository.OtpVerificationRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.OtpPurpose;
import MbemX2.example.JobForMe.enums.OtpStatus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OtpVerificationServiceTest {

    private static final String PHONE = "+237690123456";
    private static final String OTP_CODE = "123456";
    private static final String HASHED_OTP = "bcrypt-hashed-otp";

    private static final String PASSWORD_HASH =
            "$2a$10$exampleBcryptHashForTestingOnly";

    @Mock
    private OtpVerificationRepository otpVerificationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserService userService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private ObjectProvider<SmsService> smsServiceProvider;

    @Mock
    private SmsService smsService;

    @InjectMocks
    private OtpVerificationService otpVerificationService;

    private OtpVerification pendingOtp;

    @BeforeEach
    void setUp() {

        pendingOtp = createPendingOtp(OtpPurpose.REGISTRATION);

        lenient().when(passwordEncoder.encode(anyString()))
                .thenReturn(HASHED_OTP);

        lenient().when(smsServiceProvider.getIfAvailable())
                .thenReturn(smsService);
    }

    // --------------------------------------------------
    // SEND OTP
    // --------------------------------------------------

    @Test
    void sendOtpShouldGenerateAndSendOtpSuccessfully() {

        OtpRequestDto request =
                new OtpRequestDto(PHONE, OtpPurpose.REGISTRATION);

        when(userRepository.existsByPhoneNumber(PHONE))
                .thenReturn(false);

        when(otpVerificationRepository
                .findByPhoneNumberAndOtpPurposeOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.REGISTRATION))
                .thenReturn(List.of());

        when(otpVerificationRepository.save(any(OtpVerification.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = otpVerificationService.sendOtp(request);

        assertNotNull(result);
        assertTrue(result.success());
        assertEquals("OTP sent successfully.", result.message());
        assertNotNull(result.resendAvailableAt());
        assertNotNull(result.expiresAt());

        verify(passwordEncoder).encode(
                argThat(code ->
                        code != null &&
                                String.valueOf(code).matches("\\d{6}")
                )
        );

        verify(smsService).sendSms(
                eq(PHONE),
                argThat(message ->
                        message != null &&
                                String.valueOf(message).matches(
                                        "Your JobForMe verification code is \\d{6}\\. It expires in 10 minutes\\."
                                )
                )
        );

        verify(otpVerificationRepository).saveAll(List.of());
        verify(otpVerificationRepository).save(any(OtpVerification.class));
    }

    @Test
    void sendOtpShouldTrimPhoneNumber() {

        OtpRequestDto request =
                new OtpRequestDto(" " + PHONE + " ", OtpPurpose.REGISTRATION);

        when(userRepository.existsByPhoneNumber(PHONE))
                .thenReturn(false);

        when(otpVerificationRepository
                .findByPhoneNumberAndOtpPurposeOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.REGISTRATION))
                .thenReturn(List.of());

        when(otpVerificationRepository.save(any(OtpVerification.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = otpVerificationService.sendOtp(request);

        assertTrue(result.success());

        verify(smsService).sendSms(eq(PHONE), anyString());
    }

    @Test
    void sendOtpReturns503AndStoresNothingWhenTheSmsProviderFails() {

        OtpRequestDto request = new OtpRequestDto(PHONE, OtpPurpose.REGISTRATION);
        when(userRepository.existsByPhoneNumber(PHONE)).thenReturn(false);
        when(otpVerificationRepository.findByPhoneNumberAndOtpPurposeOrderByCreatedAtDesc(PHONE, OtpPurpose.REGISTRATION))
                .thenReturn(List.of());
        doThrow(new RuntimeException("provider timeout")).when(smsService).sendSms(eq(PHONE), anyString());

        var error = assertThrows(
                MbemX2.example.JobForMe.exception.ServiceUnavailableException.class,
                () -> otpVerificationService.sendOtp(request));

        assertEquals("The verification SMS could not be sent. Please try again later.", error.getMessage());
        verify(otpVerificationRepository, never()).save(any(OtpVerification.class));
        verify(otpVerificationRepository, never()).saveAll(any());
    }

    @Test
    void aTwilioRefusalIsLoggedWithoutTheRecipientsNumberOrTheCode() {

        OtpRequestDto request = new OtpRequestDto(PHONE, OtpPurpose.REGISTRATION);
        when(userRepository.existsByPhoneNumber(PHONE)).thenReturn(false);
        when(otpVerificationRepository.findByPhoneNumberAndOtpPurposeOrderByCreatedAtDesc(PHONE, OtpPurpose.REGISTRATION))
                .thenReturn(List.of());
        String twilioBody = "{\"code\": 21608, \"message\": \"The number " + PHONE + " is unverified.\", \"status\": 400}";
        doThrow(new IllegalStateException(TwilioSmsService.describeRefusal(400, twilioBody)))
                .when(smsService).sendSms(eq(PHONE), anyString());

        ch.qos.logback.classic.Logger logger =
                (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(OtpVerificationService.class);
        ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> appender =
                new ch.qos.logback.core.read.ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            assertThrows(MbemX2.example.JobForMe.exception.ServiceUnavailableException.class,
                    () -> otpVerificationService.sendOtp(request));
        } finally {
            logger.detachAppender(appender);
        }

        String logs = appender.list.stream().map(ch.qos.logback.classic.spi.ILoggingEvent::getFormattedMessage)
                .reduce("", (a, b) -> a + "\n" + b);
        assertTrue(logs.contains("Twilio error 21608"), "the diagnostic is kept: " + logs);
        assertFalse(logs.contains(PHONE.substring(1)), "no full phone number: " + logs);
        assertFalse(logs.contains("unverified"), "no provider message text: " + logs);
        verify(otpVerificationRepository, never()).save(any(OtpVerification.class));
    }

    @Test
    void sendOtpReturns503AndStoresNothingWithoutAnSmsProvider() {

        OtpRequestDto request = new OtpRequestDto(PHONE, OtpPurpose.REGISTRATION);
        when(userRepository.existsByPhoneNumber(PHONE)).thenReturn(false);
        when(otpVerificationRepository.findByPhoneNumberAndOtpPurposeOrderByCreatedAtDesc(PHONE, OtpPurpose.REGISTRATION))
                .thenReturn(List.of());
        when(smsServiceProvider.getIfAvailable()).thenReturn(null);

        assertThrows(
                MbemX2.example.JobForMe.exception.ServiceUnavailableException.class,
                () -> otpVerificationService.sendOtp(request));

        verify(otpVerificationRepository, never()).save(any(OtpVerification.class));
    }

    @Test
    void sendOtpShouldRejectNullPurpose() {

        OtpRequestDto request = new OtpRequestDto(PHONE, null);

        assertThrows(
                IllegalArgumentException.class,
                () -> otpVerificationService.sendOtp(request)
        );

        verify(smsService, never()).sendSms(anyString(), anyString());
    }

    @Test
    void sendOtpShouldRejectExistingPhoneDuringRegistration() {

        OtpRequestDto request =
                new OtpRequestDto(PHONE, OtpPurpose.REGISTRATION);

        when(userRepository.existsByPhoneNumber(PHONE))
                .thenReturn(true);

        assertThrows(
                IllegalArgumentException.class,
                () -> otpVerificationService.sendOtp(request)
        );

        verify(smsService, never()).sendSms(anyString(), anyString());
        verify(otpVerificationRepository, never()).save(any());
    }

    @Test
    void sendOtpShouldRejectUnknownPhoneDuringLogin() {

        OtpRequestDto request =
                new OtpRequestDto(PHONE, OtpPurpose.LOGIN);

        when(userRepository.existsByPhoneNumber(PHONE))
                .thenReturn(false);

        assertThrows(
                IllegalArgumentException.class,
                () -> otpVerificationService.sendOtp(request)
        );

        verify(smsService, never()).sendSms(anyString(), anyString());
    }

    @Test
    void sendOtpShouldAllowExistingPhoneDuringLogin() {

        OtpRequestDto request =
                new OtpRequestDto(PHONE, OtpPurpose.LOGIN);

        when(userRepository.existsByPhoneNumber(PHONE))
                .thenReturn(true);

        when(otpVerificationRepository
                .findByPhoneNumberAndOtpPurposeOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.LOGIN))
                .thenReturn(List.of());

        when(otpVerificationRepository.save(any(OtpVerification.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = otpVerificationService.sendOtp(request);

        assertTrue(result.success());

        verify(smsService).sendSms(eq(PHONE), anyString());
    }

    @Test
    void sendOtpShouldRejectRequestDuringResendCooldown() {

        OtpRequestDto request =
                new OtpRequestDto(PHONE, OtpPurpose.REGISTRATION);

        when(userRepository.existsByPhoneNumber(PHONE))
                .thenReturn(false);

        when(otpVerificationRepository
                .findByPhoneNumberAndOtpPurposeOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.REGISTRATION))
                .thenReturn(List.of(pendingOtp));

        // Rate limit: returned as HTTP 429.
        assertThrows(
                MbemX2.example.JobForMe.exception.TooManyRequestsException.class,
                () -> otpVerificationService.sendOtp(request)
        );

        verify(smsService, never()).sendSms(anyString(), anyString());
    }

    @Test
    void sendOtpShouldRejectRequestWhenTemporarilyBlocked() {

        OtpRequestDto request =
                new OtpRequestDto(PHONE, OtpPurpose.REGISTRATION);

        ReflectionTestUtils.setField(
                pendingOtp,
                "blockedUntil",
                LocalDateTime.now().plusMinutes(5)
        );

        ReflectionTestUtils.setField(
                pendingOtp,
                "lastSentAt",
                LocalDateTime.now().minusMinutes(5)
        );

        when(userRepository.existsByPhoneNumber(PHONE))
                .thenReturn(false);

        when(otpVerificationRepository
                .findByPhoneNumberAndOtpPurposeOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.REGISTRATION))
                .thenReturn(List.of(pendingOtp));

        // Rate limit: returned as HTTP 429.
        assertThrows(
                MbemX2.example.JobForMe.exception.TooManyRequestsException.class,
                () -> otpVerificationService.sendOtp(request)
        );

        verify(smsService, never()).sendSms(anyString(), anyString());
    }

    @Test
    void sendOtpShouldExpirePreviousPendingOtps() {

        OtpRequestDto request =
                new OtpRequestDto(PHONE, OtpPurpose.REGISTRATION);

        ReflectionTestUtils.setField(
                pendingOtp,
                "lastSentAt",
                LocalDateTime.now().minusMinutes(2)
        );

        when(userRepository.existsByPhoneNumber(PHONE))
                .thenReturn(false);

        when(otpVerificationRepository
                .findByPhoneNumberAndOtpPurposeOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.REGISTRATION))
                .thenReturn(List.of(pendingOtp));

        when(otpVerificationRepository.save(any(OtpVerification.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        otpVerificationService.sendOtp(request);

        assertEquals(OtpStatus.EXPIRED, pendingOtp.getOtpStatus());

        verify(otpVerificationRepository).saveAll(List.of(pendingOtp));
    }

    @Test
    void sendOtpShouldFailWhenSmsProviderIsUnavailable() {

        OtpRequestDto request =
                new OtpRequestDto(PHONE, OtpPurpose.REGISTRATION);

        when(userRepository.existsByPhoneNumber(PHONE))
                .thenReturn(false);

        when(otpVerificationRepository
                .findByPhoneNumberAndOtpPurposeOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.REGISTRATION))
                .thenReturn(List.of());

        when(smsServiceProvider.getIfAvailable())
                .thenReturn(null);

        // No SMS provider: returned as HTTP 503, and no OTP is saved.
        assertThrows(
                MbemX2.example.JobForMe.exception.ServiceUnavailableException.class,
                () -> otpVerificationService.sendOtp(request)
        );

        verify(otpVerificationRepository, never()).save(any());
    }

    // --------------------------------------------------
    // VERIFY OTP
    // --------------------------------------------------

    @Test
    void verifyOtpShouldReturnTrueForCorrectOtp() {

        OtpVerificationRequestDto request =
                new OtpVerificationRequestDto(
                        PHONE, OTP_CODE, OtpPurpose.REGISTRATION
                );

        when(otpVerificationRepository
                .findTopByPhoneNumberAndOtpPurposeAndOtpStatusOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.REGISTRATION, OtpStatus.PENDING))
                .thenReturn(Optional.of(pendingOtp));

        when(passwordEncoder.matches(OTP_CODE, HASHED_OTP))
                .thenReturn(true);

        ReflectionTestUtils.setField(pendingOtp, "otpCode", HASHED_OTP);

        boolean result = otpVerificationService.verifyOtp(request);

        assertTrue(result);
        assertEquals(OtpStatus.VERIFIED, pendingOtp.getOtpStatus());
        assertNotNull(pendingOtp.getVerifiedAt());

        verify(otpVerificationRepository).save(pendingOtp);
    }

    @Test
    void verifyOtpShouldReturnFalseWhenOtpDoesNotExist() {

        OtpVerificationRequestDto request =
                new OtpVerificationRequestDto(
                        PHONE, OTP_CODE, OtpPurpose.REGISTRATION
                );

        when(otpVerificationRepository
                .findTopByPhoneNumberAndOtpPurposeAndOtpStatusOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.REGISTRATION, OtpStatus.PENDING))
                .thenReturn(Optional.empty());

        assertFalse(otpVerificationService.verifyOtp(request));

        verify(otpVerificationRepository, never()).save(any());
    }

    @Test
    void verifyOtpShouldReturnFalseWhenOtpIsBlocked() {

        OtpVerificationRequestDto request =
                new OtpVerificationRequestDto(
                        PHONE, OTP_CODE, OtpPurpose.REGISTRATION
                );

        ReflectionTestUtils.setField(
                pendingOtp,
                "blockedUntil",
                LocalDateTime.now().plusMinutes(5)
        );

        when(otpVerificationRepository
                .findTopByPhoneNumberAndOtpPurposeAndOtpStatusOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.REGISTRATION, OtpStatus.PENDING))
                .thenReturn(Optional.of(pendingOtp));

        assertFalse(otpVerificationService.verifyOtp(request));

        verify(otpVerificationRepository, never()).save(any());
    }

    @Test
    void verifyOtpShouldExpireOtpWhenItsExpirationTimeHasPassed() {

        OtpVerificationRequestDto request =
                new OtpVerificationRequestDto(
                        PHONE, OTP_CODE, OtpPurpose.REGISTRATION
                );

        ReflectionTestUtils.setField(
                pendingOtp,
                "expiresAt",
                LocalDateTime.now().minusMinutes(1)
        );

        when(otpVerificationRepository
                .findTopByPhoneNumberAndOtpPurposeAndOtpStatusOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.REGISTRATION, OtpStatus.PENDING))
                .thenReturn(Optional.of(pendingOtp));

        assertFalse(otpVerificationService.verifyOtp(request));

        assertEquals(OtpStatus.EXPIRED, pendingOtp.getOtpStatus());

        verify(otpVerificationRepository).save(pendingOtp);
    }

    @Test
    void verifyOtpShouldRecordFailedAttemptForIncorrectCode() {

        OtpVerificationRequestDto request =
                new OtpVerificationRequestDto(
                        PHONE, "654321", OtpPurpose.REGISTRATION
                );

        ReflectionTestUtils.setField(pendingOtp, "otpCode", HASHED_OTP);

        when(otpVerificationRepository
                .findTopByPhoneNumberAndOtpPurposeAndOtpStatusOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.REGISTRATION, OtpStatus.PENDING))
                .thenReturn(Optional.of(pendingOtp));

        when(passwordEncoder.matches("654321", HASHED_OTP))
                .thenReturn(false);

        assertFalse(otpVerificationService.verifyOtp(request));

        assertEquals(1, pendingOtp.getAttemptCount());
        assertEquals(OtpStatus.PENDING, pendingOtp.getOtpStatus());

        verify(otpVerificationRepository).save(pendingOtp);
    }

    @Test
    void verifyOtpShouldBlockAfterThreeFailedAttempts() {

        OtpVerificationRequestDto request =
                new OtpVerificationRequestDto(
                        PHONE, "654321", OtpPurpose.REGISTRATION
                );

        ReflectionTestUtils.setField(pendingOtp, "otpCode", HASHED_OTP);

        when(otpVerificationRepository
                .findTopByPhoneNumberAndOtpPurposeAndOtpStatusOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.REGISTRATION, OtpStatus.PENDING))
                .thenReturn(Optional.of(pendingOtp));

        when(passwordEncoder.matches("654321", HASHED_OTP))
                .thenReturn(false);

        otpVerificationService.verifyOtp(request);
        otpVerificationService.verifyOtp(request);
        otpVerificationService.verifyOtp(request);

        assertEquals(3, pendingOtp.getAttemptCount());
        assertEquals(OtpStatus.BLOCKED, pendingOtp.getOtpStatus());
        assertNotNull(pendingOtp.getBlockedUntil());

        verify(otpVerificationRepository, times(3)).save(pendingOtp);
    }

    // --------------------------------------------------
    // REGISTER AFTER VERIFICATION
    // --------------------------------------------------

    @Test
    void registerAfterVerificationShouldRegisterAndConsumeOtp() {

        OtpVerification verifiedOtp =
                createVerifiedOtp(OtpPurpose.REGISTRATION);

        when(otpVerificationRepository
                .findTopByPhoneNumberAndOtpPurposeAndOtpStatusOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.REGISTRATION, OtpStatus.VERIFIED))
                .thenReturn(Optional.of(verifiedOtp));

        when(userService.registerVerifiedUser(
                "John Doe",
                PHONE,
                "john@example.com",
                PASSWORD_HASH
        )).thenReturn(null);

        var result = otpVerificationService.registerAfterVerification(
                "John Doe",
                PHONE,
                "john@example.com",
                PASSWORD_HASH
        );

        assertNull(result);
        assertEquals(OtpStatus.CONSUMED, verifiedOtp.getOtpStatus());

        verify(userService).registerVerifiedUser(
                "John Doe",
                PHONE,
                "john@example.com",
                PASSWORD_HASH
        );

        verify(otpVerificationRepository).save(verifiedOtp);
    }

    @Test
    void registerAfterVerificationShouldRejectMissingVerifiedOtp() {

        when(otpVerificationRepository
                .findTopByPhoneNumberAndOtpPurposeAndOtpStatusOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.REGISTRATION, OtpStatus.VERIFIED))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalStateException.class,
                () -> otpVerificationService.registerAfterVerification(
                        "John Doe",
                        PHONE,
                        "john@example.com",
                        PASSWORD_HASH
                )
        );

        verify(userService, never()).registerVerifiedUser(
                anyString(),
                anyString(),
                anyString(),
                anyString()
        );
    }

    // --------------------------------------------------
    // CONSUME VERIFIED OTP
    // --------------------------------------------------

    @Test
    void consumeVerifiedOtpShouldConsumeOtpSuccessfully() {

        OtpVerification verifiedOtp =
                createVerifiedOtp(OtpPurpose.LOGIN);

        when(otpVerificationRepository
                .findTopByPhoneNumberAndOtpPurposeAndOtpStatusOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.LOGIN, OtpStatus.VERIFIED))
                .thenReturn(Optional.of(verifiedOtp));

        otpVerificationService.consumeVerifiedOtp(
                PHONE, OtpPurpose.LOGIN
        );

        assertEquals(OtpStatus.CONSUMED, verifiedOtp.getOtpStatus());

        verify(otpVerificationRepository).save(verifiedOtp);
    }

    @Test
    void consumeVerifiedOtpShouldRejectMissingVerifiedOtp() {

        when(otpVerificationRepository
                .findTopByPhoneNumberAndOtpPurposeAndOtpStatusOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.LOGIN, OtpStatus.VERIFIED))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalStateException.class,
                () -> otpVerificationService.consumeVerifiedOtp(
                        PHONE, OtpPurpose.LOGIN
                )
        );

        verify(otpVerificationRepository, never()).save(any());
    }

    @Test
    void consumeVerifiedOtpShouldRejectExpiredVerifiedOtp() {

        OtpVerification verifiedOtp =
                createVerifiedOtp(OtpPurpose.LOGIN);

        ReflectionTestUtils.setField(
                verifiedOtp,
                "expiresAt",
                LocalDateTime.now().minusMinutes(1)
        );

        when(otpVerificationRepository
                .findTopByPhoneNumberAndOtpPurposeAndOtpStatusOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.LOGIN, OtpStatus.VERIFIED))
                .thenReturn(Optional.of(verifiedOtp));

        assertThrows(
                IllegalStateException.class,
                () -> otpVerificationService.consumeVerifiedOtp(
                        PHONE, OtpPurpose.LOGIN
                )
        );

        verify(otpVerificationRepository, never()).save(any());
    }

    @Test
    void consumeVerifiedOtpShouldRejectOldVerification() {

        OtpVerification verifiedOtp =
                createVerifiedOtp(OtpPurpose.LOGIN);

        ReflectionTestUtils.setField(
                verifiedOtp,
                "verifiedAt",
                LocalDateTime.now().minusMinutes(11)
        );

        when(otpVerificationRepository
                .findTopByPhoneNumberAndOtpPurposeAndOtpStatusOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.LOGIN, OtpStatus.VERIFIED))
                .thenReturn(Optional.of(verifiedOtp));

        assertThrows(
                IllegalStateException.class,
                () -> otpVerificationService.consumeVerifiedOtp(
                        PHONE, OtpPurpose.LOGIN
                )
        );
    }

    // --------------------------------------------------
    // GET LATEST OTP EXPIRATION
    // --------------------------------------------------

    @Test
    void getLatestOtpExpiryShouldReturnExpirationTime() {

        when(otpVerificationRepository
                .findTopByPhoneNumberAndOtpPurposeAndOtpStatusOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.REGISTRATION, OtpStatus.PENDING))
                .thenReturn(Optional.of(pendingOtp));

        LocalDateTime result =
                otpVerificationService.getLatestOtpExpiry(
                        PHONE, OtpPurpose.REGISTRATION
                );

        assertEquals(pendingOtp.getExpiresAt(), result);
    }

    @Test
    void getLatestOtpExpiryShouldReturnNullWhenNoPendingOtpExists() {

        when(otpVerificationRepository
                .findTopByPhoneNumberAndOtpPurposeAndOtpStatusOrderByCreatedAtDesc(
                        PHONE, OtpPurpose.REGISTRATION, OtpStatus.PENDING))
                .thenReturn(Optional.empty());

        LocalDateTime result =
                otpVerificationService.getLatestOtpExpiry(
                        PHONE, OtpPurpose.REGISTRATION
                );

        assertNull(result);
    }

    // --------------------------------------------------
    // HELPER METHODS
    // --------------------------------------------------

    private OtpVerification createPendingOtp(OtpPurpose purpose) {

        return OtpVerification.create(
                PHONE,
                HASHED_OTP,
                purpose
        );
    }

    private OtpVerification createVerifiedOtp(OtpPurpose purpose) {

        OtpVerification otp = createPendingOtp(purpose);

        otp.markAsVerified();

        return otp;
    }
}
