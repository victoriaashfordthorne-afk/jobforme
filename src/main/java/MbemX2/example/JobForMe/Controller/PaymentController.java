package MbemX2.example.JobForMe.Controller;



import MbemX2.example.JobForMe.Dto.Payment.PaymentInstructionsResponseDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentProofRequestDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentRequestDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentResponseDto;
import MbemX2.example.JobForMe.Security.UserPrincipal;
import MbemX2.example.JobForMe.Service.PaymentInstructionsService;
import MbemX2.example.JobForMe.Service.PaymentService;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@Tag(
        name = "Payments",
        description = "Manage provider credit purchase payments."
)
public class PaymentController {

    private final PaymentService paymentService;
    private final PaymentInstructionsService paymentInstructionsService;

    // Payment instructions (official details, empty until configured by the platform)
    @GetMapping("/instructions")
    @PreAuthorize("hasRole('SERVICE_PROVIDER')")
    @Operation(
            summary = "Get Mobile Money payment instructions",
            description = "Returns, for MTN Mobile Money and Orange Money, whether the method is available and, "
                    + "when it is, the account to pay and the instructions in French and English. A method is "
                    + "unavailable (details null) until the platform configures its official payment details."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Instructions for both payment methods."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "User does not have the service provider role.")
    })
    public ResponseEntity<List<PaymentInstructionsResponseDto>> getPaymentInstructions() {

        return ResponseEntity.ok(paymentInstructionsService.getInstructions());
    }

    // Payment history of the authenticated provider
    @GetMapping("/me")
    @PreAuthorize("hasRole('SERVICE_PROVIDER')")
    @Operation(
            summary = "Get my payments",
            description = "Returns the authenticated provider's payments, newest first."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Payments retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "User does not have the service provider role."),
            @ApiResponse(responseCode = "404", description = "User or provider profile not found.")
    })
    public ResponseEntity<List<PaymentResponseDto>> getMyPayments(
            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(paymentService.getMyPayments(principal.getUserId()));
    }

    // Provider submits (or corrects while pending) the operator transaction ID
    @PatchMapping("/{paymentId}/proof")
    @PreAuthorize("hasRole('SERVICE_PROVIDER')")
    @Operation(
            summary = "Submit the operator transaction ID of a payment",
            description = "Records the transaction ID that MTN Mobile Money or Orange Money gave the provider after "
                    + "paying. It can be corrected while the payment is pending. Every submitted ID stays "
                    + "permanently reserved for this payment and can never be used for another payment with "
                    + "the same method. An administrator then verifies and confirms or rejects the payment."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Transaction ID recorded."),
            @ApiResponse(responseCode = "400", description = "Missing or badly formatted transaction ID."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Not a service provider, or the payment belongs to another provider."),
            @ApiResponse(responseCode = "404", description = "Payment not found."),
            @ApiResponse(responseCode = "409", description = "The payment is no longer pending, or the transaction ID has already been used.")
    })
    public ResponseEntity<PaymentResponseDto> submitOperatorTransactionId(
            @Parameter(description = "Unique payment identifier.", example = "1")
            @PathVariable Long paymentId,

            @Valid @RequestBody PaymentProofRequestDto request,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                paymentService.submitOperatorTransactionId(principal.getUserId(), paymentId, request)
        );
    }

    // Initialize payment
    @PostMapping
    @PreAuthorize("hasRole('SERVICE_PROVIDER')")
    @Operation(
            summary = "Initialize a credit purchase payment",
            description = "Creates a pending payment for the authenticated provider using an available credit package. "
                    + "This endpoint does not itself initiate a real mobile money transaction: the provider pays "
                    + "manually using the instructions from GET /api/payments/instructions, then submits the "
                    + "operator transaction ID. The reference has the form JF- followed by 8 characters. "
                    + "Returns 503 while the chosen method has no configured payment details."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Pending payment created successfully."
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid payment request."
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Authentication required."
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "User does not have the service provider role."
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "User, provider profile, or credit package not found."
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "The credit package is currently unavailable."
            ),
            @ApiResponse(
                    responseCode = "503",
                    description = "Payments with this method are not available yet (no official payment details configured)."
            )
    })
    public ResponseEntity<PaymentResponseDto> initializePayment(

            @Valid
            @RequestBody PaymentRequestDto request,

            @AuthenticationPrincipal UserPrincipal principal) {

        PaymentResponseDto response =
                paymentService.initializePayment(
                        principal.getUserId(),
                        request
                );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
    }

    // Retrieve payment details
    @GetMapping("/{paymentId}")
    @PreAuthorize("hasRole('SERVICE_PROVIDER')")
    @Operation(
            summary = "Get payment details",
            description = "Retrieves payment information belonging to the authenticated service provider."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Payment retrieved successfully."
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Authentication required."
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Payment does not belong to the authenticated provider."
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Payment not found."
            )
    })
    public ResponseEntity<PaymentResponseDto> getPaymentById(

            @Parameter(
                    description = "Unique payment identifier.",
                    example = "1"
            )
            @PathVariable Long paymentId,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                paymentService.getPaymentById(
                        paymentId,
                        principal.getUserId()
                )
        );
    }
}

