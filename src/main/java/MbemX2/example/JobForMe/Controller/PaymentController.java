package MbemX2.example.JobForMe.Controller;



import MbemX2.example.JobForMe.Dto.Payment.PaymentRequestDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentResponseDto;
import MbemX2.example.JobForMe.Security.UserPrincipal;
import MbemX2.example.JobForMe.Service.PaymentService;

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

    // Initialize payment
    @PostMapping
    @PreAuthorize("hasRole('SERVICE_PROVIDER')")
    @Operation(
            summary = "Initialize a credit purchase payment",
            description = "Creates a pending payment for the authenticated provider using an available credit package. This endpoint does not itself initiate a real mobile money transaction."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Pending payment created successfully."
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid payment request or unavailable package."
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

