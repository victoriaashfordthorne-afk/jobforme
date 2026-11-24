package MbemX2.example.JobForMe.Controller;



import MbemX2.example.JobForMe.Dto.Refund.RefundRequestDto;
import MbemX2.example.JobForMe.Dto.Refund.RefundResponseDto;
import MbemX2.example.JobForMe.Security.UserPrincipal;
import MbemX2.example.JobForMe.Service.RefundService;
import MbemX2.example.JobForMe.enums.RefundStatus;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/refunds")
@RequiredArgsConstructor
@Validated
@Tag(
        name = "Refunds",
        description = "Endpoints for submitting and managing payment refund requests."
)
public class RefundController {

    private final RefundService refundService;

    // PROVIDER: Submit a refund request
    @PostMapping
    @PreAuthorize("hasRole('SERVICE_PROVIDER')")
    @Operation(
            summary = "Request a payment refund",
            description = "Allows an authenticated service provider to request a refund for their own successful payment."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Refund request submitted successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid request or payment is not eligible for a refund."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Service-provider access required."),
            @ApiResponse(responseCode = "404", description = "Payment or provider profile not found.")
    })
    public ResponseEntity<RefundResponseDto> requestRefund(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody RefundRequestDto request
    ) {

        RefundResponseDto response = refundService.requestRefund(
                principal.getUserId(),
                request
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // PROVIDER: View own refund requests
    @GetMapping("/me")
    @PreAuthorize("hasRole('SERVICE_PROVIDER')")
    @Operation(
            summary = "Get my refund requests",
            description = "Returns all refund requests belonging to the authenticated service provider."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Refund requests retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Service-provider access required."),
            @ApiResponse(responseCode = "404", description = "Provider profile not found.")
    })
    public ResponseEntity<List<RefundResponseDto>> getMyRefundRequests(
            @AuthenticationPrincipal UserPrincipal principal
    ) {

        return ResponseEntity.ok(
                refundService.getMyRefundRequests(principal.getUserId())
        );
    }

    // ADMIN: View refund requests by status
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Get refund requests by status",
            description = "Allows administrators to filter refund requests by their current status."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Refund requests retrieved successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid refund status."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator access required.")
    })
    public ResponseEntity<List<RefundResponseDto>> getRefundRequestsByStatus(
            @Parameter(
                    description = "Refund status used to filter requests.",
                    example = "PENDING"
            )
            @RequestParam RefundStatus status
    ) {

        return ResponseEntity.ok(
                refundService.getRefundRequestsByStatus(status)
        );
    }

    // ADMIN: View one refund request
    @GetMapping("/{refundRequestId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Get a refund request",
            description = "Allows an administrator to retrieve the details of a specific refund request."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Refund request retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator access required."),
            @ApiResponse(responseCode = "404", description = "Refund request not found.")
    })
    public ResponseEntity<RefundResponseDto> getRefundRequestById(
            @Parameter(description = "Refund request identifier.", example = "1")
            @PathVariable Long refundRequestId
    ) {

        return ResponseEntity.ok(
                refundService.getRefundRequestById(refundRequestId)
        );
    }

    // ADMIN: Approve a refund request
    @PatchMapping("/{refundRequestId}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Approve a refund request",
            description = "Allows an administrator to approve a pending refund request. Approval does not itself transfer money."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Refund request approved successfully."),
            @ApiResponse(responseCode = "400", description = "Refund request is not pending."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator access required."),
            @ApiResponse(responseCode = "404", description = "Refund request not found.")
    })
    public ResponseEntity<RefundResponseDto> approveRefund(
            @Parameter(description = "Refund request identifier.", example = "1")
            @PathVariable Long refundRequestId,

            @Parameter(description = "Optional administrator response.")
            @RequestParam(required = false)
            @Size(max = 1000)
            String adminResponse
    ) {

        return ResponseEntity.ok(
                refundService.approveRefund(refundRequestId, adminResponse)
        );
    }

    // ADMIN: Reject a refund request
    @PatchMapping("/{refundRequestId}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Reject a refund request",
            description = "Allows an administrator to reject a pending refund request. A rejection reason is required."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Refund request rejected successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid rejection reason or refund request is not pending."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator access required."),
            @ApiResponse(responseCode = "404", description = "Refund request not found.")
    })
    public ResponseEntity<RefundResponseDto> rejectRefund(
            @Parameter(description = "Refund request identifier.", example = "1")
            @PathVariable Long refundRequestId,

            @Parameter(description = "Reason for rejecting the refund.")
            @RequestParam
            @NotBlank
            @Size(max = 1000)
            String adminResponse
    ) {

        return ResponseEntity.ok(
                refundService.rejectRefund(refundRequestId, adminResponse)
        );
    }

    // ADMIN: Confirm completed refund
    @PatchMapping("/{refundRequestId}/complete")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Mark a refund as completed",
            description = "Confirms that the approved refund has actually been processed. This also marks the associated payment as refunded."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Refund marked as completed successfully."),
            @ApiResponse(responseCode = "400", description = "Refund must be approved before completion."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator access required."),
            @ApiResponse(responseCode = "404", description = "Refund request not found.")
    })
    public ResponseEntity<RefundResponseDto> completeRefund(
            @Parameter(description = "Refund request identifier.", example = "1")
            @PathVariable Long refundRequestId
    ) {

        return ResponseEntity.ok(
                refundService.completeRefund(refundRequestId)
        );
    }
}

