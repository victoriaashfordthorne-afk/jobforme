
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
import MbemX2.example.JobForMe.enums.RoleName;

import MbemX2.example.JobForMe.exception.OperationForbiddenException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import lombok.RequiredArgsConstructor;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class AuthenticationService {

    private static final String GOOGLE_SUBJECT = "PENDING_GOOGLE_SUBJECT";
    private static final String GOOGLE_EMAIL = "PENDING_GOOGLE_EMAIL";
    private static final String GOOGLE_NAME = "PENDING_GOOGLE_NAME";
    private static final String GOOGLE_PHOTO = "PENDING_GOOGLE_PHOTO";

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
        ).orElseThrow(() -> new IllegalArgumentException(
                "Invalid email or password."
        ));

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new OperationForbiddenException(
                    "Your account is suspended. Please contact support."
            );
        }

        if (!user.hasPassword()
                || !passwordEncoder.matches(
                password,
                user.getPasswordHash()
        )) {
            throw new IllegalArgumentException(
                    "Invalid email or password."
            );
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
