
package MbemX2.example.JobForMe.Controller;

import MbemX2.example.JobForMe.Dto.Auth.LoginRequestDto;
import MbemX2.example.JobForMe.Dto.Auth.RegistrationRequestDto;
import MbemX2.example.JobForMe.Dto.Auth.AuthenticationResponseDto;
import MbemX2.example.JobForMe.Dto.Auth.GoogleCodeExchangeRequestDto;
import MbemX2.example.JobForMe.Dto.Auth.GoogleLinkRequestDto;
import MbemX2.example.JobForMe.Security.GoogleLoginCodeStore;

import MbemX2.example.JobForMe.Dto.OTP.OtpRequestDto;
import MbemX2.example.JobForMe.Dto.OTP.OtpSendResponseDto;
import MbemX2.example.JobForMe.Dto.OTP.OtpVerificationRequestDto;

import MbemX2.example.JobForMe.Service.AuthenticationService;
import MbemX2.example.JobForMe.Service.OtpVerificationService;

import MbemX2.example.JobForMe.enums.OtpPurpose;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(
        name = "Authentication",
        description = "Endpoints for account registration, OTP verification and authentication."
)
public class AuthController {

    private final AuthenticationService authenticationService;
    private final OtpVerificationService otpVerificationService;
    private final GoogleLoginCodeStore googleLoginCodeStore;

    /**
     * Sends an OTP for new account registration.
     */
    @PostMapping("/register/send-otp")
    @Operation(
            summary = "Request registration OTP",
            description = "Sends a six-digit verification code to a phone number for new account registration."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Registration OTP sent successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid request or an account already exists."),
            @ApiResponse(responseCode = "429", description = "OTP requests are temporarily restricted."),
            @ApiResponse(responseCode = "500", description = "SMS delivery failed or SMS provider is unavailable.")
    })
    public ResponseEntity<OtpSendResponseDto> sendRegistrationOtp(
            @Valid @RequestBody OtpRequestDto request
    ) {

        OtpRequestDto registrationRequest = new OtpRequestDto(
                request.phoneNumber(),
                OtpPurpose.REGISTRATION
        );

        OtpSendResponseDto response =
                otpVerificationService.sendOtp(registrationRequest);

        return ResponseEntity.ok(response);
    }

    /**
     * Registers a new account after phone OTP verification.
     */
    @PostMapping("/register")
    @Operation(
            summary = "Register a new account",
            description = "Verifies the registration OTP, securely stores the password and creates a new account."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Account registered successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid OTP or registration information."),
            @ApiResponse(responseCode = "409", description = "An account already exists with this phone number or email.")
    })
    public ResponseEntity<AuthenticationResponseDto> register(
            @Valid @RequestBody RegistrationRequestDto request
    ) {

        OtpVerificationRequestDto otpRequest =
                new OtpVerificationRequestDto(
                        request.phoneNumber(),
                        request.otpCode(),
                        OtpPurpose.REGISTRATION
                );

        AuthenticationResponseDto response =
                authenticationService.register(
                        request.fullName(),
                        request.email(),
                        request.password(),
                        otpRequest
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    /**
     * Authenticates an existing user using email and password.
     */
    @PostMapping("/login")
    @Operation(
            summary = "Login with email and password",
            description = "Authenticates an existing account using its registered email address and password, then returns a JWT access token."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Login successful."),
            @ApiResponse(responseCode = "400", description = "Invalid email or password."),
            @ApiResponse(responseCode = "403", description = "The account is suspended.")
    })
    public ResponseEntity<AuthenticationResponseDto> login(
            @Valid @RequestBody LoginRequestDto request
    ) {

        AuthenticationResponseDto response =
                authenticationService.login(
                        request.email(),
                        request.password()
                );

        return ResponseEntity.ok(response);
    }

    /**
     * Exchanges the one-time code from a Google sign-in for the normal JobForMe JWT.
     */
    @PostMapping("/google/exchange")
    @Operation(
            summary = "Finish a Google sign-in",
            description = "After Google sign-in, the browser is redirected to the web app with a one-time code. "
                    + "The app exchanges it here for the account's JWT. Each code works once, within 60 seconds."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Signed in."),
            @ApiResponse(responseCode = "400", description = "Missing, unknown, used or expired code.")
    })
    public ResponseEntity<AuthenticationResponseDto> exchangeGoogleCode(
            @Valid @RequestBody GoogleCodeExchangeRequestDto request
    ) {

        return googleLoginCodeStore.redeem(request.code())
                .map(ResponseEntity::ok)
                .orElseThrow(() -> new IllegalArgumentException(
                        "This Google sign-in has expired. Please sign in with Google again."
                ));
    }

    /**
     * Links Google to the existing account that uses the same email, once its owner has entered
     * the account's password. Never linked on email alone.
     */
    @PostMapping("/google/link")
    @Operation(
            summary = "Link Google to an existing account",
            description = "Used after a Google sign-in when an unlinked JobForMe account already uses the same email "
                    + "(redirect status=link_required). The user proves ownership with that account's password. "
                    + "Requires the Google sign-in session cookie. At most 5 wrong passwords per Google sign-in."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Google linked; signed in."),
            @ApiResponse(responseCode = "400", description = "Incorrect password."),
            @ApiResponse(responseCode = "403", description = "The account is suspended."),
            @ApiResponse(responseCode = "409", description = "No pending Google sign-in, or the account cannot be linked."),
            @ApiResponse(responseCode = "429", description = "Too many incorrect passwords.")
    })
    public ResponseEntity<AuthenticationResponseDto> linkGoogleAccount(
            @Valid @RequestBody GoogleLinkRequestDto request,
            HttpServletRequest httpServletRequest
    ) {

        return ResponseEntity.ok(
                authenticationService.linkGoogleAccount(httpServletRequest, request.password())
        );
    }

    /**
     * Completes Google registration after phone number verification.
     */
    @PostMapping("/google/complete-registration")
    @Operation(
            summary = "Complete Google registration",
            description = "Completes registration for a new Google user after successful phone OTP verification."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Google registration completed successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid or expired OTP."),
            @ApiResponse(responseCode = "401", description = "Google registration session is missing or expired.")
    })
    public ResponseEntity<AuthenticationResponseDto> completeGoogleRegistration(
            @Valid @RequestBody OtpVerificationRequestDto request,
            HttpServletRequest httpServletRequest
    ) {

        OtpVerificationRequestDto otpRequest =
                new OtpVerificationRequestDto(
                        request.phoneNumber(),
                        request.otpCode(),
                        OtpPurpose.REGISTRATION
                );

        AuthenticationResponseDto response =
                authenticationService.completeGoogleRegistration(
                        httpServletRequest,
                        otpRequest
                );

        return ResponseEntity.ok(response);
    }
}
