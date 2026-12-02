
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Auth.AuthenticationResponseDto;
import MbemX2.example.JobForMe.Dto.OTP.OtpVerificationRequestDto;
import MbemX2.example.JobForMe.Dto.User.UserResponseDto;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Security.JwtProperties;
import MbemX2.example.JobForMe.Security.JwtService;
import MbemX2.example.JobForMe.enums.AccountStatus;
import MbemX2.example.JobForMe.enums.OtpPurpose;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

    @Mock
    private OtpVerificationService otpVerificationService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserService userService;

    @Mock
    private JwtService jwtService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpSession session;

    @Mock
    private GoogleAccountService googleAccountService;

    private AuthenticationService authenticationService;

    private static final String PHONE_NUMBER = "+237690123456";
    private static final String OTP_CODE = "482193";
    private static final String EMAIL = "user@example.com";
    private static final String FULL_NAME = "Test User";
    private static final String PASSWORD = "StrongPassword123!";
    private static final String PASSWORD_HASH = "$2a$10$exampleBcryptHashForTestingOnly";
    private static final String JWT_TOKEN = "test-jwt-token";

    @BeforeEach
    void setUp() {

        JwtProperties jwtProperties = new JwtProperties(
                "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
                1800000L
        );

        authenticationService = new AuthenticationService(
                googleAccountService,
                otpVerificationService,
                userRepository,
                userService,
                jwtService,
                jwtProperties,
                passwordEncoder
        );
    }

    private OtpVerificationRequestDto registrationOtp() {
        return new OtpVerificationRequestDto(
                PHONE_NUMBER,
                OTP_CODE,
                OtpPurpose.REGISTRATION
        );
    }

    private OtpVerificationRequestDto loginOtp() {
        return new OtpVerificationRequestDto(
                PHONE_NUMBER,
                OTP_CODE,
                OtpPurpose.LOGIN
        );
    }

    private UserResponseDto userResponse() {
        return new UserResponseDto(
                1L,
                FULL_NAME,
                PHONE_NUMBER,
                EMAIL,
                null,
                AccountStatus.ACTIVE,
                Set.of(),
                null
        );
    }

    private void mockJwtGeneration() {
        when(jwtService.generateToken(
                eq(1L),
                eq(PHONE_NUMBER),
                anySet()
        )).thenReturn(JWT_TOKEN);
    }

    // ---------------------------------------------------------
    // REGISTRATION TESTS
    // ---------------------------------------------------------

    @Test
    void register_shouldRejectWrongOtpPurpose() {

        OtpVerificationRequestDto otp = loginOtp();

        assertThrows(
                IllegalArgumentException.class,
                () -> authenticationService.register(
                        FULL_NAME,
                        EMAIL,
                        PASSWORD,
                        otp
                )
        );

        verifyNoInteractions(otpVerificationService);
    }

    @Test
    void register_shouldRejectBlankPassword() {

        assertThrows(
                IllegalArgumentException.class,
                () -> authenticationService.register(
                        FULL_NAME,
                        EMAIL,
                        " ",
                        registrationOtp()
                )
        );

        verifyNoInteractions(otpVerificationService);
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void register_shouldRejectInvalidOtp() {

        OtpVerificationRequestDto otp = registrationOtp();

        when(otpVerificationService.verifyOtp(otp))
                .thenReturn(false);

        assertThrows(
                IllegalArgumentException.class,
                () -> authenticationService.register(
                        FULL_NAME,
                        EMAIL,
                        PASSWORD,
                        otp
                )
        );

        verify(otpVerificationService).verifyOtp(otp);
        verifyNoInteractions(passwordEncoder);

        verify(otpVerificationService, never())
                .registerAfterVerification(
                        anyString(),
                        anyString(),
                        anyString(),
                        anyString()
                );
    }

    @Test
    void register_shouldRegisterUserAndReturnAuthenticationResponse() {

        OtpVerificationRequestDto otp = registrationOtp();

        UserResponseDto expectedUser = userResponse();

        when(otpVerificationService.verifyOtp(otp))
                .thenReturn(true);

        when(passwordEncoder.encode(PASSWORD))
                .thenReturn(PASSWORD_HASH);

        when(otpVerificationService.registerAfterVerification(
                FULL_NAME,
                PHONE_NUMBER,
                EMAIL,
                PASSWORD_HASH
        )).thenReturn(expectedUser);

        mockJwtGeneration();

        AuthenticationResponseDto response =
                authenticationService.register(
                        FULL_NAME,
                        EMAIL,
                        PASSWORD,
                        otp
                );

        assertNotNull(response);
        assertEquals(JWT_TOKEN, response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals(1800000L, response.expiresIn());
        assertEquals(1L, response.userId());
        assertEquals(FULL_NAME, response.fullName());
        assertEquals(PHONE_NUMBER, response.phoneNumber());
        assertEquals(EMAIL, response.email());
        assertNotNull(response.roles());
        assertTrue(response.roles().isEmpty());

        verify(otpVerificationService).verifyOtp(otp);
        verify(passwordEncoder).encode(PASSWORD);

        verify(otpVerificationService).registerAfterVerification(
                FULL_NAME,
                PHONE_NUMBER,
                EMAIL,
                PASSWORD_HASH
        );

        verify(jwtService).generateToken(
                1L,
                PHONE_NUMBER,
                Set.of()
        );
    }

    // ---------------------------------------------------------
    // EMAIL AND PASSWORD LOGIN TESTS
    // ---------------------------------------------------------

    @Test
    void login_shouldRejectBlankEmail() {

        assertThrows(
                IllegalArgumentException.class,
                () -> authenticationService.login("", PASSWORD)
        );

        verifyNoInteractions(userRepository);
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void login_shouldRejectBlankPassword() {

        assertThrows(
                IllegalArgumentException.class,
                () -> authenticationService.login(EMAIL, " ")
        );

        verifyNoInteractions(userRepository);
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void login_shouldRejectUnknownEmail() {

        when(userRepository.findByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> authenticationService.login(EMAIL, PASSWORD)
        );

        verify(userRepository).findByEmailIgnoreCase(EMAIL);
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void login_shouldRejectSuspendedAccount() {

        User user = mock(User.class);

        when(userRepository.findByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(user));

        when(user.getAccountStatus())
                .thenReturn(AccountStatus.SUSPENDED);

        // Suspended account: returned as HTTP 403.
        assertThrows(
                MbemX2.example.JobForMe.exception.OperationForbiddenException.class,
                () -> authenticationService.login(EMAIL, PASSWORD)
        );

        verify(userRepository).findByEmailIgnoreCase(EMAIL);
        verify(user, never()).hasPassword();
        verifyNoInteractions(passwordEncoder);
        verifyNoInteractions(userService, jwtService);
    }

    @Test
    void login_shouldRejectGoogleOnlyAccountWithoutPassword() {

        User user = mock(User.class);

        when(userRepository.findByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(user));

        when(user.getAccountStatus())
                .thenReturn(AccountStatus.ACTIVE);

        when(user.hasPassword()).thenReturn(false);

        assertThrows(
                IllegalArgumentException.class,
                () -> authenticationService.login(EMAIL, PASSWORD)
        );

        verify(user).hasPassword();
        verifyNoInteractions(passwordEncoder);
        verifyNoInteractions(userService, jwtService);
    }

    @Test
    void login_shouldRejectIncorrectPassword() {

        User user = mock(User.class);

        when(userRepository.findByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(user));

        when(user.getAccountStatus())
                .thenReturn(AccountStatus.ACTIVE);

        when(user.hasPassword()).thenReturn(true);

        when(user.getPasswordHash())
                .thenReturn(PASSWORD_HASH);

        when(passwordEncoder.matches(PASSWORD, PASSWORD_HASH))
                .thenReturn(false);

        assertThrows(
                IllegalArgumentException.class,
                () -> authenticationService.login(EMAIL, PASSWORD)
        );

        verify(passwordEncoder).matches(PASSWORD, PASSWORD_HASH);
        verifyNoInteractions(userService, jwtService);
    }

    @Test
    void login_shouldAuthenticateUserSuccessfully() {

        User user = mock(User.class);

        when(userRepository.findByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(user));

        when(user.getAccountStatus())
                .thenReturn(AccountStatus.ACTIVE);

        when(user.hasPassword()).thenReturn(true);

        when(user.getPasswordHash())
                .thenReturn(PASSWORD_HASH);

        when(passwordEncoder.matches(PASSWORD, PASSWORD_HASH))
                .thenReturn(true);

        when(userService.getUserById(1L))
                .thenReturn(userResponse());

        when(user.getId()).thenReturn(1L);

        mockJwtGeneration();

        AuthenticationResponseDto response =
                authenticationService.login(EMAIL, PASSWORD);

        assertNotNull(response);
        assertEquals(JWT_TOKEN, response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals(1800000L, response.expiresIn());
        assertEquals(1L, response.userId());
        assertEquals(FULL_NAME, response.fullName());
        assertEquals(PHONE_NUMBER, response.phoneNumber());
        assertEquals(EMAIL, response.email());

        verify(userRepository).findByEmailIgnoreCase(EMAIL);
        verify(passwordEncoder).matches(PASSWORD, PASSWORD_HASH);
        verify(userService).getUserById(1L);

        verify(jwtService).generateToken(
                1L,
                PHONE_NUMBER,
                Set.of()
        );

        verifyNoInteractions(otpVerificationService);
    }

    // ---------------------------------------------------------
    // GOOGLE REGISTRATION TESTS
    // ---------------------------------------------------------

    @Test
    void completeGoogleRegistration_shouldRejectWrongOtpPurpose() {

        OtpVerificationRequestDto otp = loginOtp();

        assertThrows(
                IllegalArgumentException.class,
                () -> authenticationService.completeGoogleRegistration(
                        request,
                        otp
                )
        );

        verifyNoInteractions(request, otpVerificationService);
    }

    @Test
    void completeGoogleRegistration_shouldRejectExpiredSession() {

        OtpVerificationRequestDto otp = registrationOtp();

        when(request.getSession(false)).thenReturn(null);

        assertThrows(
                IllegalStateException.class,
                () -> authenticationService.completeGoogleRegistration(
                        request,
                        otp
                )
        );

        verify(request).getSession(false);
        verifyNoInteractions(otpVerificationService, userService);
    }

    @Test
    void completeGoogleRegistration_shouldRejectIncompleteGoogleInformation() {

        OtpVerificationRequestDto otp = registrationOtp();

        when(request.getSession(false)).thenReturn(session);

        when(session.getAttribute("PENDING_GOOGLE_SUBJECT"))
                .thenReturn(null);

        when(session.getAttribute("PENDING_GOOGLE_EMAIL"))
                .thenReturn(EMAIL);

        when(session.getAttribute("PENDING_GOOGLE_NAME"))
                .thenReturn(FULL_NAME);

        assertThrows(
                IllegalStateException.class,
                () -> authenticationService.completeGoogleRegistration(
                        request,
                        otp
                )
        );

        verifyNoInteractions(otpVerificationService, userService);
    }

    @Test
    void completeGoogleRegistration_shouldRejectInvalidOtp() {

        OtpVerificationRequestDto otp = registrationOtp();

        when(request.getSession(false)).thenReturn(session);

        when(session.getAttribute("PENDING_GOOGLE_SUBJECT"))
                .thenReturn("google-subject-123");

        when(session.getAttribute("PENDING_GOOGLE_EMAIL"))
                .thenReturn(EMAIL);

        when(session.getAttribute("PENDING_GOOGLE_NAME"))
                .thenReturn(FULL_NAME);

        when(session.getAttribute("PENDING_GOOGLE_PHOTO"))
                .thenReturn("https://example.com/photo.jpg");

        when(otpVerificationService.verifyOtp(otp))
                .thenReturn(false);

        assertThrows(
                IllegalArgumentException.class,
                () -> authenticationService.completeGoogleRegistration(
                        request,
                        otp
                )
        );

        verify(otpVerificationService).verifyOtp(otp);

        verifyNoInteractions(userService, jwtService);

        verify(session, never()).removeAttribute(anyString());
    }

    @Test
    void completeGoogleRegistration_shouldRegisterAndAuthenticateUserSuccessfully() {

        OtpVerificationRequestDto otp = registrationOtp();

        UserResponseDto expectedUser = userResponse();

        String googleSubject = "google-subject-123";
        String photoUrl = "https://example.com/photo.jpg";

        when(request.getSession(false)).thenReturn(session);

        when(session.getAttribute("PENDING_GOOGLE_SUBJECT"))
                .thenReturn(googleSubject);

        when(session.getAttribute("PENDING_GOOGLE_EMAIL"))
                .thenReturn(EMAIL);

        when(session.getAttribute("PENDING_GOOGLE_NAME"))
                .thenReturn(FULL_NAME);

        when(session.getAttribute("PENDING_GOOGLE_PHOTO"))
                .thenReturn(photoUrl);

        when(otpVerificationService.verifyOtp(otp))
                .thenReturn(true);

        when(userService.registerGoogleVerifiedUser(
                FULL_NAME,
                PHONE_NUMBER,
                EMAIL,
                googleSubject,
                photoUrl
        )).thenReturn(expectedUser);

        mockJwtGeneration();

        AuthenticationResponseDto response =
                authenticationService.completeGoogleRegistration(
                        request,
                        otp
                );

        assertNotNull(response);
        assertEquals(JWT_TOKEN, response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals(1800000L, response.expiresIn());
        assertEquals(1L, response.userId());
        assertEquals(FULL_NAME, response.fullName());
        assertEquals(PHONE_NUMBER, response.phoneNumber());
        assertEquals(EMAIL, response.email());

        verify(otpVerificationService).verifyOtp(otp);

        verify(userService).registerGoogleVerifiedUser(
                FULL_NAME,
                PHONE_NUMBER,
                EMAIL,
                googleSubject,
                photoUrl
        );

        verify(otpVerificationService).consumeVerifiedOtp(
                PHONE_NUMBER,
                OtpPurpose.REGISTRATION
        );

        verify(session).removeAttribute("PENDING_GOOGLE_SUBJECT");
        verify(session).removeAttribute("PENDING_GOOGLE_EMAIL");
        verify(session).removeAttribute("PENDING_GOOGLE_NAME");
        verify(session).removeAttribute("PENDING_GOOGLE_PHOTO");

        verify(jwtService).generateToken(
                1L,
                PHONE_NUMBER,
                Set.of()
        );
    }
}
