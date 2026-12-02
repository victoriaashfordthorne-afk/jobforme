package MbemX2.example.JobForMe.Dto.Payment;


import MbemX2.example.JobForMe.enums.PaymentMethod;
import MbemX2.example.JobForMe.enums.PaymentStatus;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "Response containing information about a mobile money payment.")
public record PaymentResponseDto(

        @Schema(description = "Unique identifier of the payment.", example = "1")
        Long id,

        @Schema(description = "Payment method used.", example = "MTN_MOBILE_MONEY")
        PaymentMethod paymentMethod,

        @Schema(description = "Current payment status.", example = "PENDING")
        PaymentStatus paymentStatus,

        @Schema(description = "Amount paid in XAF.", example = "5000.00")
        BigDecimal amount,

        @Schema(description = "Number of credits purchased.", example = "10")
        Integer creditsToReceive,

        @Schema(description = "Unique payment transaction reference.")
        String transactionReference,

        @Schema(description = "Date and time when payment was completed.")
        LocalDateTime paidAt,

        @Schema(description = "Date and time when the payment was initiated.")
        LocalDateTime createdAt,

        // ---- Added for manual confirmation (additive fields; existing fields unchanged) ----

        @Schema(description = "Mobile Money number the provider paid from.", example = "+237690000000")
        String paymentPhoneNumber,

        @Schema(description = "Current operator transaction ID (normalised). Null until submitted.",
                example = "OP-EXAMPLE-12345", nullable = true)
        String operatorTransactionId,

        @Schema(description = "When the provider last submitted the operator transaction ID.", nullable = true)
        LocalDateTime proofSubmittedAt,

        @Schema(description = "When an administrator confirmed or rejected the payment.", nullable = true)
        LocalDateTime reviewedAt,

        @Schema(description = "Rejection reason, or the administrator's note on confirmation.", nullable = true)
        String reviewNote,

        @Schema(description = "When the money was returned (refund completed). Null unless REFUNDED.", nullable = true)
        LocalDateTime refundedAt

) {
}
