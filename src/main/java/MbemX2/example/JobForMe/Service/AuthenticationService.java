
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Auth.AuthenticationResponseDto;
import MbemX2.example.JobForMe.Dto.OTP.OtpVerificationRequestDto;
import MbemX2.example.JobForMe.Dto.User.UserResponseDto;

import MbemX2.example.JobForMe.Entity.User;

import MbemX2.example.JobForMe.Repository.UserRepository;

import MbemX2.example.JobForMe.Security.JwtProperties;
import MbemX2.example.JobForMe.Security.JwtService;
import MbemX2.example.JobForMe.Security.OAuth2AuthenticationSuccessHandler;

import MbemX2.example.JobForMe.enums.AccountStatus;
import MbemX2.example.JobForMe.enums.OtpPurpose;
import MbemX2.example.JobForMe.enums.RoleName;

import MbemX2.example.JobForMe.exception.OperationForbiddenException;
import MbemX2.example.JobForMe.exception.TooManyRequestsException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AuthenticationService {

    private static final String GOOGLE_SUBJECT = "PENDING_GOOGLE_SUBJECT";
    private static final String GOOGLE_EMAIL = "PENDING_GOOGLE_EMAIL";
    private static final String GOOGLE_NAME = "PENDING_GOOGLE_NAME";
    private static final String GOOGLE_PHOTO = "PENDING_GOOGLE_PHOTO";
    private static final String GOOGLE_LINK_USER_ID = OAuth2AuthenticationSuccessHandler.GOOGLE_LINK_USER_ID;
    private static final String GOOGLE_LINK_ATTEMPTS = OAuth2AuthenticationSuccessHandler.GOOGLE_LINK_ATTEMPTS;
    static final int MAX_GOOGLE_LINK_ATTEMPTS = 5;
    /** Same format BCryptPasswordEncoder accepts ($2a$, $2b$ or $2y$, cost, 53 characters). */
    private static final java.util.regex.Pattern BCRYPT_HASH =
            java.util.regex.Pattern.compile("\\A\\$2([aby])?\\$\\d\\d\\$[./0-9A-Za-z]{53}");

    private final GoogleAccountService googleAccountService;
    private final OtpVerificationService otpVerificationService;
    private final UserRepository userRepository;
    private final UserService userService;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final PasswordEncoder passwordEncoder;

    /**
     * Registers a new user after phone OTP verification.
     */
    public AuthenticationResponseDto register(
            String fullName,
            String email,
            String password,
            OtpVerificationRequestDto otpRequest
    ) {

        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException(
                    "Password is required."
            );
        }

        if (otpRequest.otpPurpose() != OtpPurpose.REGISTRATION) {
            throw new IllegalArgumentException(
                    "A registration OTP is required."
            );
        }

        boolean verified = otpVerificationService.verifyOtp(otpRequest);

        if (!verified) {
            throw new IllegalArgumentException(
                    "Invalid, expired or blocked OTP."
            );
        }

        // Hash the password before passing it to the account creation process.
        String passwordHash = passwordEncoder.encode(password);

        UserResponseDto user =
                otpVerificationService.registerAfterVerification(
                        fullName,
                        otpRequest.phoneNumber(),
                        email,
                        passwordHash
                );

        return createAuthenticationResponse(user);
    }

    /**
     * Authenticates an existing user using email and password.
     */
    public AuthenticationResponseDto login(
            String email,
            String password
    ) {

        if (email == null || email.isBlank()
                || password == null || password.isBlank()) {
            throw new IllegalArgumentException(
                    "Email and password are required."
            );
        }

        User user = userRepository.findByEmailIgnoreCase(
                email.trim()
        ).orElse(null);

        // The response is the same for every failure (no account enumeration); the server log
        // records the actual reason, without the password or the hash.
        if (user == null) {
            log.info("Login refused: no account uses the email {}.", maskEmail(email));
            throw new IllegalArgumentException("Invalid email or password.");
        }

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new OperationForbiddenException(
                    "Your account is suspended. Please contact support."
            );
        }

        if (!user.hasPassword()) {
            log.info("Login refused for user #{}: the account has no password (Google-only account).", user.getId());
            throw new IllegalArgumentException("Invalid email or password.");
        }

        // The password encoder alone decides; the format check only explains a refusal in the log.
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            if (BCRYPT_HASH.matcher(user.getPasswordHash()).matches()) {
                log.info("Login refused for user #{}: wrong password.", user.getId());
            } else {
                log.warn("Login refused for user #{}: the stored password is not a BCrypt hash, so no password "
                        + "can match it. It was probably written to the database directly instead of through "
                        + "registration or the administrator bootstrap.", user.getId());
            }
            throw new IllegalArgumentException("Invalid email or password.");
        }

        UserResponseDto userResponse =
                userService.getUserById(user.getId());

        return createAuthenticationResponse(userResponse);
    }

    /**
     * Completes Google registration after phone OTP verification.
     */
    public AuthenticationResponseDto completeGoogleRegistration(
            HttpServletRequest request,
            OtpVerificationRequestDto otpRequest
    ) {

        if (otpRequest.otpPurpose() != OtpPurpose.REGISTRATION) {
            throw new IllegalArgumentException(
                    "A registration OTP is required."
            );
        }

        HttpSession session = request.getSession(false);

        if (session == null) {
            throw new IllegalStateException(
                    "Your Google registration session has expired. Please sign in with Google again."
            );
        }

        String googleSubject =
                (String) session.getAttribute(GOOGLE_SUBJECT);

        String email =
                (String) session.getAttribute(GOOGLE_EMAIL);

        String fullName =
                (String) session.getAttribute(GOOGLE_NAME);

        String profilePhoto =
                (String) session.getAttribute(GOOGLE_PHOTO);

        if (googleSubject == null || email == null || fullName == null) {
            throw new IllegalStateException(
                    "Google registration information is incomplete. Please sign in with Google again."
            );
        }

        boolean verified = otpVerificationService.verifyOtp(otpRequest);

        if (!verified) {
            throw new IllegalArgumentException(
                    "Invalid, expired or blocked OTP."
            );
        }

        UserResponseDto user = userService.registerGoogleVerifiedUser(
                fullName,
                otpRequest.phoneNumber(),
                email,
                googleSubject,
                profilePhoto
        );

        otpVerificationService.consumeVerifiedOtp(
                otpRequest.phoneNumber(),
                OtpPurpose.REGISTRATION
        );

        AuthenticationResponseDto authenticationResponse =
                createAuthenticationResponse(user);

        session.removeAttribute(GOOGLE_SUBJECT);
        session.removeAttribute(GOOGLE_EMAIL);
        session.removeAttribute(GOOGLE_NAME);
        session.removeAttribute(GOOGLE_PHOTO);

        return authenticationResponse;
    }

    /**
     * Links a Google identity to the existing account that uses the same email, after the user
     * proved they own that account by entering its JobForMe password (status=link_required).
     * At most {@value #MAX_GOOGLE_LINK_ATTEMPTS} wrong passwords per Google sign-in; then the
     * pending sign-in is discarded and the user must start again with Google.
     */
    public AuthenticationResponseDto linkGoogleAccount(HttpServletRequest request, String password) {

        HttpSession session = request.getSession(false);

        String googleSubject;
        String email;
        Long userId;
        Integer attempts;
        try {
            googleSubject = session == null ? null : (String) session.getAttribute(GOOGLE_SUBJECT);
            email = session == null ? null : (String) session.getAttribute(GOOGLE_EMAIL);
            userId = session == null ? null : (Long) session.getAttribute(GOOGLE_LINK_USER_ID);
            attempts = session == null ? null : (Integer) session.getAttribute(GOOGLE_LINK_ATTEMPTS);
        } catch (IllegalStateException invalidatedSession) {
            googleSubject = null;
            email = null;
            userId = null;
            attempts = null;
        }

        if (session == null || googleSubject == null || email == null || userId == null) {
            throw new IllegalStateException(
                    "Your Google sign-in has expired. Please sign in with Google again.");
        }

        int used = attempts == null ? 0 : attempts;

        if (used >= MAX_GOOGLE_LINK_ATTEMPTS) {
            session.invalidate();
            throw new TooManyRequestsException(
                    "Too many incorrect passwords. Please sign in with Google again.");
        }

        User user;
        try {
            user = googleAccountService.linkAfterPasswordCheck(userId, googleSubject, email, password);
        } catch (IllegalArgumentException wrongPassword) {
            session.setAttribute(GOOGLE_LINK_ATTEMPTS, used + 1);
            if (used + 1 >= MAX_GOOGLE_LINK_ATTEMPTS) {
                session.invalidate();
            }
            throw wrongPassword;
        } catch (RuntimeException notLinkable) {
            session.invalidate();
            throw notLinkable;
        }

        // The pending Google sign-in is finished: the app uses the JWT from now on.
        session.invalidate();

        return createAuthenticationResponse(userService.getUserById(user.getId()));
    }

    /** "a***@example.com": enough to recognise an account in a log, without writing the full address. */
    static String maskEmail(String email) {
        String value = email == null ? "" : email.trim();
        int at = value.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        return value.charAt(0) + "***" + value.substring(at);
    }

    /**
     * Creates the authentication response containing the JWT and user details.
     */
    private AuthenticationResponseDto createAuthenticationResponse(
            UserResponseDto user
    ) {

        Set<String> roles = user.roles().stream()
                .map(RoleName::name)
                .collect(Collectors.toSet());

        String accessToken = jwtService.generateToken(
                user.id(),
                user.phoneNumber(),
                roles
        );

        return new AuthenticationResponseDto(
                accessToken,
                "Bearer",
                jwtProperties.expirationMs(),
                user.id(),
                user.fullName(),
                user.phoneNumber(),
                user.email(),
                roles
        );
    }
}
