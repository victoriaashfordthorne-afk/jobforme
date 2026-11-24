package MbemX2.example.JobForMe.Controller;



import MbemX2.example.JobForMe.Dto.Admin.CreditAdjustmentRequestDto;
import MbemX2.example.JobForMe.Dto.Admin.RefundReviewRequestDto;
import MbemX2.example.JobForMe.Dto.User.UserSuspensionRequestDto;
import MbemX2.example.JobForMe.Dto.User.UserSuspensionResponseDto;
import MbemX2.example.JobForMe.Dto.Credit.CreditPackageResponseDto;
import MbemX2.example.JobForMe.Dto.Credit.CreditTransactionResponseDto;
import MbemX2.example.JobForMe.Dto.CreditDto.CreditPackageRequestDto;
import MbemX2.example.JobForMe.Dto.Job.JobResponseDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentResponseDto;
import MbemX2.example.JobForMe.Dto.Provider.ProviderProfileResponseDto;
import MbemX2.example.JobForMe.Dto.Refund.RefundResponseDto;
import MbemX2.example.JobForMe.Dto.User.UserResponseDto;
import MbemX2.example.JobForMe.Security.UserPrincipal;
import MbemX2.example.JobForMe.Service.AdminService;
import MbemX2.example.JobForMe.enums.JobStatus;
import MbemX2.example.JobForMe.enums.PaymentStatus;
import MbemX2.example.JobForMe.enums.ProviderStatus;
import MbemX2.example.JobForMe.enums.RefundStatus;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(
        name = "Administrator",
        description = "Endpoints for managing users, providers, jobs, credits, payments and platform operations."
)
public class AdminController {

    private final AdminService adminService;

    // =========================================================
    // USER MANAGEMENT
    // =========================================================

    @GetMapping("/users")
    @Operation(
            summary = "Get all users",
            description = "Retrieves all registered users on the platform."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Users retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<List<UserResponseDto>> getAllUsers(
            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                adminService.getAllUsers(principal.getUserId())
        );
    }

    @GetMapping("/users/{userId}")
    @Operation(
            summary = "Get user details",
            description = "Retrieves the details of a specific registered user."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User retrieved successfully."),
            @ApiResponse(responseCode = "404", description = "User not found."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<UserResponseDto> getUserDetails(
            @Parameter(description = "ID of the user.", example = "10")
            @PathVariable Long userId,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                adminService.getUserDetails(
                        principal.getUserId(),
                        userId
                )
        );
    }

    // =========================================================
    // USER SUSPENSIONS
    // =========================================================

    @PostMapping("/users/{userId}/suspend")
    @Operation(
            summary = "Suspend a user account",
            description = "Suspends a user account and records the suspension reason."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User suspended successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid suspension request."),
            @ApiResponse(responseCode = "404", description = "User not found."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<UserSuspensionResponseDto> suspendUser(
            @PathVariable Long userId,

            @Valid @RequestBody UserSuspensionRequestDto request,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                adminService.suspendUser(
                        principal.getUserId(),
                        userId,
                        request
                )
        );
    }

    @PatchMapping("/users/{userId}/reactivate")
    @Operation(
            summary = "Reactivate a suspended user",
            description = "Reactivates a previously suspended user account."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User reactivated successfully."),
            @ApiResponse(responseCode = "404", description = "User or suspension not found."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<UserSuspensionResponseDto> reactivateUser(
            @PathVariable Long userId,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                adminService.reactivateUser(
                        principal.getUserId(),
                        userId
                )
        );
    }

    @GetMapping("/users/{userId}/suspensions")
    @Operation(
            summary = "Get user suspension history",
            description = "Retrieves all suspension records belonging to a particular user."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Suspension history retrieved."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<List<UserSuspensionResponseDto>> getUserSuspensionHistory(
            @PathVariable Long userId,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                adminService.getUserSuspensionHistory(
                        principal.getUserId(),
                        userId
                )
        );
    }

    @GetMapping("/suspensions/active")
    @Operation(
            summary = "Get all active suspensions",
            description = "Retrieves all currently active user suspensions."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Active suspensions retrieved."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<List<UserSuspensionResponseDto>> getAllActiveSuspensions(
            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                adminService.getAllActiveSuspensions(
                        principal.getUserId()
                )
        );
    }

    // =========================================================
    // PROVIDER PROFILE MANAGEMENT
    // =========================================================

    @GetMapping("/provider-profiles")
    @Operation(
            summary = "Get all provider profiles",
            description = "Retrieves all provider profiles, including incomplete and suspended profiles."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Provider profiles retrieved."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<List<ProviderProfileResponseDto>> getAllProviderProfiles(
            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                adminService.getAllProviderProfiles(
                        principal.getUserId()
                )
        );
    }

    @GetMapping("/provider-profiles/{providerProfileId}")
    @Operation(
            summary = "Get provider profile details",
            description = "Retrieves one provider profile by its identifier."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Provider profile retrieved."),
            @ApiResponse(responseCode = "404", description = "Provider profile not found."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<ProviderProfileResponseDto> getProviderProfile(
            @PathVariable Long providerProfileId,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                adminService.getProviderProfile(
                        principal.getUserId(),
                        providerProfileId
                )
        );
    }

    @GetMapping("/provider-profiles/status/{status}")
    @Operation(
            summary = "Get provider profiles by status",
            description = "Filters provider profiles using their activation status."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Provider profiles retrieved."),
            @ApiResponse(responseCode = "400", description = "Invalid provider status."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<List<ProviderProfileResponseDto>> getProviderProfilesByStatus(
            @PathVariable ProviderStatus status,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                adminService.getProviderProfilesByStatus(
                        principal.getUserId(),
                        status
                )
        );
    }

    @PatchMapping("/provider-profiles/{providerProfileId}/suspend")
    @Operation(
            summary = "Suspend a provider profile",
            description = "Suspends an active provider profile and records the administrative action."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Provider profile suspended."),
            @ApiResponse(responseCode = "404", description = "Provider profile not found."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<ProviderProfileResponseDto> suspendProviderProfile(
            @PathVariable Long providerProfileId,

            @AuthenticationPrincipal UserPrincipal principal,

            HttpServletRequest httpRequest) {

        return ResponseEntity.ok(
                adminService.suspendProviderProfile(
                        principal.getUserId(),
                        providerProfileId,
                        httpRequest.getRemoteAddr()
                )
        );
    }

    // =========================================================
    // JOB MANAGEMENT
    // =========================================================

    @GetMapping("/jobs/status/{status}")
    @Operation(
            summary = "Get jobs by status",
            description = "Retrieves jobs filtered by their current status."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Jobs retrieved successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid job status."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<List<JobResponseDto>> getJobsByStatus(
            @PathVariable JobStatus status,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                adminService.getJobsByStatus(
                        principal.getUserId(),
                        status
                )
        );
    }

    @PatchMapping("/jobs/{jobId}/suspend")
    @Operation(
            summary = "Suspend a job",
            description = "Suspends an active job and records the reason in the audit log."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Job suspended successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid suspension reason or job state."),
            @ApiResponse(responseCode = "404", description = "Job not found."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<JobResponseDto> suspendJob(
            @PathVariable Long jobId,

            @Parameter(description = "Reason for suspending the job.", example = "Violation of platform rules.")
            @RequestParam String reason,

            @AuthenticationPrincipal UserPrincipal principal,

            HttpServletRequest httpRequest) {

        return ResponseEntity.ok(
                adminService.suspendJob(
                        principal.getUserId(),
                        jobId,
                        reason,
                        httpRequest.getRemoteAddr()
                )
        );
    }

    @PatchMapping("/jobs/{jobId}/reactivate")
    @Operation(
            summary = "Reactivate a job",
            description = "Reactivates a previously suspended job."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Job reactivated successfully."),
            @ApiResponse(responseCode = "400", description = "Job cannot be reactivated."),
            @ApiResponse(responseCode = "404", description = "Job not found."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<JobResponseDto> reactivateJob(
            @PathVariable Long jobId,

            @AuthenticationPrincipal UserPrincipal principal,

            HttpServletRequest httpRequest) {

        return ResponseEntity.ok(
                adminService.reactivateJob(
                        principal.getUserId(),
                        jobId,
                        httpRequest.getRemoteAddr()
                )
        );
    }

    // =========================================================
    // CREDIT MANAGEMENT
    // =========================================================

    @PatchMapping("/provider-profiles/{providerProfileId}/credits")
    @Operation(
            summary = "Adjust provider credits",
            description = "Allows an administrator to add or deduct credits from a provider's balance."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Credits adjusted successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid credit adjustment."),
            @ApiResponse(responseCode = "404", description = "Provider profile not found."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<CreditTransactionResponseDto> adjustProviderCredits(
            @PathVariable Long providerProfileId,

            @Valid @RequestBody CreditAdjustmentRequestDto request,

            @AuthenticationPrincipal UserPrincipal principal,

            HttpServletRequest httpRequest) {

        return ResponseEntity.ok(
                adminService.adjustProviderCredits(
                        principal.getUserId(),
                        providerProfileId,
                        request,
                        httpRequest.getRemoteAddr()
                )
        );
    }

    // =========================================================
    // CREDIT PACKAGE MANAGEMENT
    // =========================================================

    @PostMapping("/credit-packages")
    @Operation(
            summary = "Create a credit package",
            description = "Creates a new credit package available to service providers."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Credit package created."),
            @ApiResponse(responseCode = "400", description = "Invalid package information."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<CreditPackageResponseDto> createCreditPackage(
            @Valid @RequestBody CreditPackageRequestDto request,

            @AuthenticationPrincipal UserPrincipal principal,

            HttpServletRequest httpRequest) {

        return ResponseEntity.status(HttpStatus.CREATED).body(
                adminService.createCreditPackage(
                        principal.getUserId(),
                        request,
                        httpRequest.getRemoteAddr()
                )
        );
    }

    @PutMapping("/credit-packages/{packageId}")
    @Operation(
            summary = "Update a credit package",
            description = "Updates the details of an existing credit package."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Credit package updated."),
            @ApiResponse(responseCode = "400", description = "Invalid package information."),
            @ApiResponse(responseCode = "404", description = "Credit package not found."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<CreditPackageResponseDto> updateCreditPackage(
            @PathVariable Long packageId,

            @Valid @RequestBody CreditPackageRequestDto request,

            @AuthenticationPrincipal UserPrincipal principal,

            HttpServletRequest httpRequest) {

        return ResponseEntity.ok(
                adminService.updateCreditPackage(
                        principal.getUserId(),
                        packageId,
                        request,
                        httpRequest.getRemoteAddr()
                )
        );
    }

    @PatchMapping("/credit-packages/{packageId}/activate")
    @Operation(
            summary = "Activate a credit package",
            description = "Makes an existing credit package available for purchase."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Credit package activated."),
            @ApiResponse(responseCode = "404", description = "Credit package not found."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<CreditPackageResponseDto> activateCreditPackage(
            @PathVariable Long packageId,

            @AuthenticationPrincipal UserPrincipal principal,

            HttpServletRequest httpRequest) {

        return ResponseEntity.ok(
                adminService.activateCreditPackage(
                        principal.getUserId(),
                        packageId,
                        httpRequest.getRemoteAddr()
                )
        );
    }

    @PatchMapping("/credit-packages/{packageId}/deactivate")
    @Operation(
            summary = "Deactivate a credit package",
            description = "Removes an existing credit package from available purchases."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Credit package deactivated."),
            @ApiResponse(responseCode = "404", description = "Credit package not found."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<CreditPackageResponseDto> deactivateCreditPackage(
            @PathVariable Long packageId,

            @AuthenticationPrincipal UserPrincipal principal,

            HttpServletRequest httpRequest) {

        return ResponseEntity.ok(
                adminService.deactivateCreditPackage(
                        principal.getUserId(),
                        packageId,
                        httpRequest.getRemoteAddr()
                )
        );
    }

    // =========================================================
    // PAYMENT MANAGEMENT
    // =========================================================

    @GetMapping("/payments")
    @Operation(
            summary = "Get all payments",
            description = "Retrieves all payment records on the platform."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Payments retrieved successfully."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<List<PaymentResponseDto>> getAllPayments(
            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                adminService.getAllPayments(principal.getUserId())
        );
    }

    @GetMapping("/payments/{paymentId}")
    @Operation(
            summary = "Get payment details",
            description = "Retrieves the details of a particular payment."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Payment retrieved successfully."),
            @ApiResponse(responseCode = "404", description = "Payment not found."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<PaymentResponseDto> getPaymentDetails(
            @PathVariable Long paymentId,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                adminService.getPaymentDetails(
                        principal.getUserId(),
                        paymentId
                )
        );
    }

    @GetMapping("/payments/status/{status}")
    @Operation(
            summary = "Get payments by status",
            description = "Retrieves payment records filtered by payment status."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Payments retrieved successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid payment status."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<List<PaymentResponseDto>> getPaymentsByStatus(
            @PathVariable PaymentStatus status,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                adminService.getPaymentsByStatus(
                        principal.getUserId(),
                        status
                )
        );
    }

    // =========================================================
    // REFUND MANAGEMENT
    // =========================================================

    @GetMapping("/refunds")
    @Operation(
            summary = "Get all refund requests",
            description = "Retrieves all refund requests submitted by providers."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Refund requests retrieved."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<List<RefundResponseDto>> getAllRefundRequests(
            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                adminService.getAllRefundRequests(principal.getUserId())
        );
    }

    @GetMapping("/refunds/status/{status}")
    @Operation(
            summary = "Get refund requests by status",
            description = "Retrieves refund requests filtered by their current status."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Refund requests retrieved."),
            @ApiResponse(responseCode = "400", description = "Invalid refund status."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<List<RefundResponseDto>> getRefundRequestsByStatus(
            @PathVariable RefundStatus status,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                adminService.getRefundRequestsByStatus(
                        principal.getUserId(),
                        status
                )
        );
    }

    @GetMapping("/refunds/{refundRequestId}")
    @Operation(
            summary = "Get refund request details",
            description = "Retrieves the complete details of a particular refund request."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Refund request retrieved."),
            @ApiResponse(responseCode = "404", description = "Refund request not found."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<RefundResponseDto> getRefundRequestDetails(
            @PathVariable Long refundRequestId,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                adminService.getRefundRequestDetails(
                        principal.getUserId(),
                        refundRequestId
                )
        );
    }

    @PatchMapping("/refunds/{refundRequestId}/review")
    @Operation(
            summary = "Review a refund request",
            description = "Approves or rejects a pending refund request and records the administrator's decision."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Refund request reviewed successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid refund decision."),
            @ApiResponse(responseCode = "404", description = "Refund request not found."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<RefundResponseDto> reviewRefundRequest(
            @PathVariable Long refundRequestId,

            @Valid @RequestBody RefundReviewRequestDto request,

            @AuthenticationPrincipal UserPrincipal principal,

            HttpServletRequest httpRequest) {

        return ResponseEntity.ok(
                adminService.reviewRefundRequest(
                        principal.getUserId(),
                        refundRequestId,
                        request.decision(),
                        request.adminResponse(),
                        httpRequest.getRemoteAddr()
                )
        );
    }
}

