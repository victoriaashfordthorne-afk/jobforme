package MbemX2.example.JobForMe.Controller;




import MbemX2.example.JobForMe.Dto.PhoneChange.PhoneChangeRequestDto;
import MbemX2.example.JobForMe.Dto.PhoneChange.PhoneChangeResponseDto;
import MbemX2.example.JobForMe.Security.UserPrincipal;
import MbemX2.example.JobForMe.Service.PhoneChangeService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/phone-changes")
@RequiredArgsConstructor
@Validated
@PreAuthorize("isAuthenticated()")
@Tag(
        name = "Phone Number Changes",
        description = "Endpoints for requesting, verifying, and reviewing phone number changes."
)
public class PhoneChangeController {

    private final PhoneChangeService phoneChangeService;

    // Request a phone number change
    @PostMapping("/me")
    @Operation(
            summary = "Request a phone number change",
            description = "Creates a phone change request and sends an OTP to the new phone number."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Phone change request created and OTP sent."),
            @ApiResponse(responseCode = "400", description = "Invalid phone number or phone number already registered."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "404", description = "User not found."),
            @ApiResponse(responseCode = "409", description = "A pending request already exists for this phone number.")
    })
    public ResponseEntity<PhoneChangeResponseDto> requestPhoneChange(
            @Valid @RequestBody PhoneChangeRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {

        PhoneChangeResponseDto response =
                phoneChangeService.requestPhoneChange(
                        principal.getUserId(),
                        request
                );

        return ResponseEntity.ok(response);
    }

    // Verify the new phone number using OTP
    @PostMapping("/me/verify")
    @Operation(
            summary = "Verify a new phone number",
            description = "Verifies the OTP sent to the requested new phone number. The phone number is not changed until an administrator approves the request."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "New phone number verified successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid or expired OTP."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "404", description = "User not found."),
            @ApiResponse(responseCode = "409", description = "No pending phone change request exists.")
    })
    public ResponseEntity<PhoneChangeResponseDto> verifyNewPhoneNumber(
            @Parameter(
                    description = "Six-digit OTP sent to the new phone number.",
                    example = "482193"
            )
            @RequestParam
            @NotBlank(message = "OTP code is required.")
            @Pattern(
                    regexp = "^\\d{6}$",
                    message = "OTP code must contain exactly six digits."
            )
            String otpCode,

            @AuthenticationPrincipal UserPrincipal principal
    ) {

        PhoneChangeResponseDto response =
                phoneChangeService.verifyNewPhoneNumber(
                        principal.getUserId(),
                        otpCode
                );

        return ResponseEntity.ok(response);
    }

    // Get all phone change requests belonging to the authenticated user
    @GetMapping("/me")
    @Operation(
            summary = "Get my phone change requests",
            description = "Returns all phone change requests belonging to the authenticated user, ordered from newest to oldest."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Phone change requests retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "404", description = "User not found.")
    })
    public ResponseEntity<List<PhoneChangeResponseDto>> getMyPhoneChangeRequests(
            @AuthenticationPrincipal UserPrincipal principal
    ) {

        return ResponseEntity.ok(
                phoneChangeService.getRequestsByUser(
                        principal.getUserId()
                )
        );
    }

    // Administrator: Get requests by status
    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Get phone change requests by status",
            description = "Allows administrators to retrieve phone change requests filtered by status."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Requests retrieved successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid request status."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator privileges required.")
    })
    public ResponseEntity<List<PhoneChangeResponseDto>> getRequestsByStatus(
            @Parameter(
                    description = "Request status: PENDING, APPROVED, or REJECTED.",
                    example = "PENDING"
            )
            @RequestParam
            @Pattern(
                    regexp = "^(PENDING|APPROVED|REJECTED)$",
                    message = "Status must be PENDING, APPROVED, or REJECTED."
            )
            String status
    ) {

        return ResponseEntity.ok(
                phoneChangeService.getRequestsByStatus(status)
        );
    }

    // Administrator: Approve or reject a phone change request
    @PatchMapping("/admin/{requestId}/review")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Review a phone change request",
            description = "Allows an administrator to approve or reject a phone change request. Approval is possible only after OTP verification."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Phone change request reviewed successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid review request or new phone number not verified."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator privileges required."),
            @ApiResponse(responseCode = "404", description = "Phone change request not found."),
            @ApiResponse(responseCode = "409", description = "Phone number already registered or request already reviewed.")
    })
    public ResponseEntity<PhoneChangeResponseDto> reviewPhoneChangeRequest(
            @Parameter(
                    description = "Phone change request identifier.",
                    example = "1"
            )
            @PathVariable Long requestId,

            @Parameter(
                    description = "Set true to approve or false to reject.",
                    example = "true"
            )
            @RequestParam boolean approved,

            @Parameter(
                    description = "Administrator's explanation for the decision.",
                    example = "Phone number verified successfully."
            )
            @RequestParam(required = false) String adminResponse,

            @AuthenticationPrincipal UserPrincipal principal
    ) {

        PhoneChangeResponseDto response =
                phoneChangeService.reviewPhoneChangeRequest(
                        principal.getUserId(),
                        requestId,
                        approved,
                        adminResponse
                );

        return ResponseEntity.ok(response);
    }
}

