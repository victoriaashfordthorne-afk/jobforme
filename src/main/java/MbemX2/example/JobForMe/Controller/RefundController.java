package MbemX2.example.JobForMe.Controller;



import MbemX2.example.JobForMe.Dto.Refund.CancelRefundRequestDto;
import MbemX2.example.JobForMe.Dto.Refund.CompleteRefundRequestDto;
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

import jakarta.servlet.http.HttpServletRequest;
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
            description = "Allows an authenticated service provider to request a refund for their own successful payment. "
                    + "Only one refund request can ever be made per payment, including after a rejection or "
                    + "cancellation. Submitting a request does not change credits."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Refund request submitted successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid request."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Not a service provider, or the payment belongs to another provider."),
            @ApiResponse(responseCode = "404", description = "Payment or provider profile not found."),
            @ApiResponse(responseCode = "409", description = "The payment is not SUCCESSFUL, or a refund request already exists for it.")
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
            description = "Approves a pending refund request. A reason is required. Approval is only a decision: "
                    + "it does not send any money and does not change credits. Credits are reversed only when "
                    + "the refund is completed. Same business logic as PATCH /api/admin/refunds/{id}/review."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Refund request approved."),
            @ApiResponse(responseCode = "400", description = "Missing or blank reason."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator access required."),
            @ApiResponse(responseCode = "404", description = "Refund request not found."),
            @ApiResponse(responseCode = "409", description = "The refund request is not pending.")
    })
    public ResponseEntity<RefundResponseDto> approveRefund(
            @Parameter(description = "Refund request identifier.", example = "1")
            @PathVariable Long refundRequestId,

            @Parameter(description = "Required reason for approving the refund.", required = true)
            @RequestParam
            @NotBlank
            @Size(max = 1000)
            String adminResponse,

            @AuthenticationPrincipal UserPrincipal principal,

            HttpServletRequest httpRequest
    ) {

        return ResponseEntity.ok(
                refundService.approveRefund(
                        principal.getUserId(), refundRequestId, adminResponse, httpRequest.getRemoteAddr())
        );
    }

    // ADMIN: Reject a refund request
    @PatchMapping("/{refundRequestId}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Reject a refund request",
            description = "Rejects a pending refund request. A reason is required. No new refund request can be "
                    + "made for the same payment afterwards. Same business logic as PATCH /api/admin/refunds/{id}/review."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Refund request rejected."),
            @ApiResponse(responseCode = "400", description = "Missing or blank reason."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator access required."),
            @ApiResponse(responseCode = "404", description = "Refund request not found."),
            @ApiResponse(responseCode = "409", description = "The refund request is not pending.")
    })
    public ResponseEntity<RefundResponseDto> rejectRefund(
            @Parameter(description = "Refund request identifier.", example = "1")
            @PathVariable Long refundRequestId,

            @Parameter(description = "Required reason for rejecting the refund.", required = true)
            @RequestParam
            @NotBlank
            @Size(max = 1000)
            String adminResponse,

            @AuthenticationPrincipal UserPrincipal principal,

            HttpServletRequest httpRequest
    ) {

        return ResponseEntity.ok(
                refundService.rejectRefund(
                        principal.getUserId(), refundRequestId, adminResponse, httpRequest.getRemoteAddr())
        );
    }

    // ADMIN: Cancel an approved refund before any money was sent
    @PatchMapping("/{refundRequestId}/cancel")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Cancel an approved refund",
            description = "Cancels an APPROVED refund before any money was sent, with a required reason. The status "
                    + "becomes CANCELLED (distinct from REJECTED). No credits change. A completed refund can never "
                    + "be cancelled, and a pending request must be rejected instead. No new refund request can be "
                    + "made for the same payment afterwards."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Refund cancelled."),
            @ApiResponse(responseCode = "400", description = "Missing or blank reason."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator access required."),
            @ApiResponse(responseCode = "404", description = "Refund request not found."),
            @ApiResponse(responseCode = "409", description = "The refund is not APPROVED (pending, rejected, cancelled or completed).")
    })
    public ResponseEntity<RefundResponseDto> cancelRefund(
            @Parameter(description = "Refund request identifier.", example = "1")
            @PathVariable Long refundRequestId,

            @Valid @RequestBody CancelRefundRequestDto request,

            @AuthenticationPrincipal UserPrincipal principal,

            HttpServletRequest httpRequest
    ) {

        return ResponseEntity.ok(
                refundService.cancelRefund(
                        principal.getUserId(), refundRequestId, request.reason(), httpRequest.getRemoteAddr())
        );
    }

    // ADMIN: Record that the money of an approved refund was actually sent back
    @PatchMapping("/{refundRequestId}/complete")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Complete a refund (money sent back)",
            description = "Records that the money of an APPROVED refund was actually sent back by MTN Mobile Money or "
                    + "Orange Money. In one atomic operation: the payout operator transaction ID is reserved "
                    + "permanently for the payment's method, the FULL purchased credits are reversed (the balance "
                    + "may become negative, which blocks job applications until it is restored), a REFUND ledger "
                    + "entry linked to the payment is recorded, the payment becomes REFUNDED, and an audit entry "
                    + "and a notification are written. amountRefunded must equal the payment amount and currency "
                    + "must be XAF. Repeating the call with the same details returns the refund unchanged; with "
                    + "different details it returns 409."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Refund completed, or already completed with the same details (no change)."),
            @ApiResponse(responseCode = "400", description = "Missing or invalid payout ID, amount, currency or note."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Administrator access required."),
            @ApiResponse(responseCode = "404", description = "Refund request not found."),
            @ApiResponse(responseCode = "409", description = "Not APPROVED; already completed with different details; amount or "
                    + "currency does not match; payout ID already reserved; or payment not SUCCESSFUL.")
    })
    public ResponseEntity<RefundResponseDto> completeRefund(
            @Parameter(description = "Refund request identifier.", example = "1")
            @PathVariable Long refundRequestId,

            @Valid @RequestBody CompleteRefundRequestDto request,

            @AuthenticationPrincipal UserPrincipal principal,

            HttpServletRequest httpRequest
    ) {

        return ResponseEntity.ok(
                refundService.completeRefund(
                        principal.getUserId(), refundRequestId, request, httpRequest.getRemoteAddr())
        );
    }
}

