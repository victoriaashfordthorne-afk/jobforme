
package MbemX2.example.JobForMe.Controller;

import MbemX2.example.JobForMe.Dto.Auth.LoginRequestDto;
import MbemX2.example.JobForMe.Dto.Auth.RegistrationRequestDto;
import MbemX2.example.JobForMe.Dto.Auth.AuthenticationResponseDto;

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
