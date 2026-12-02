package MbemX2.example.JobForMe.Dto.Refund;


import MbemX2.example.JobForMe.enums.RefundStatus;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "Response containing information about a payment refund request.")
public record RefundResponseDto(

        @Schema(description = "Unique identifier of the refund request.", example = "1")
        Long id,

        @Schema(description = "ID of the associated payment.", example = "5")
        Long paymentId,

        @Schema(description = "Amount associated with the payment in XAF.", example = "5000.00")
        BigDecimal amount,

        @Schema(description = "Reason provided for requesting the refund.")
        String reason,

        @Schema(description = "Current status of the refund request.", example = "PENDING")
        RefundStatus status,

        @Schema(description = "Administrator's response to the request.")
        String adminResponse,

        @Schema(description = "Date and time when the refund was requested.")
        LocalDateTime createdAt,

        @Schema(description = "Date and time when the refund request was approved or rejected.")
        LocalDateTime reviewedAt,

        // ---- Added in step 4 (additive fields; existing fields unchanged) ----

        @Schema(description = "JobForMe reference of the refunded payment.", example = "JF-ABCD2345")
        String paymentTransactionReference,

        @Schema(description = "Credits reversed when the refund is completed (the full purchase).", example = "10")
        Integer creditsToReverse,

        @Schema(description = "When the administrator recorded that the money was sent back.", nullable = true)
        LocalDateTime completedAt,

        @Schema(description = "Operator transaction ID of the money sent back.", nullable = true)
        String refundOperatorTransactionId,

        @Schema(description = "Amount sent back.", example = "5000.00", nullable = true)
        BigDecimal refundedAmount,

        @Schema(description = "Currency of the amount sent back (always XAF).", example = "XAF", nullable = true)
        String refundedCurrency,

        @Schema(description = "Administrator's note on completion.", nullable = true)
        String completionNote,

        @Schema(description = "When the approved refund was cancelled.", nullable = true)
        LocalDateTime cancelledAt,

        @Schema(description = "Reason for cancelling the approved refund.", nullable = true)
        String cancellationReason

) {
}