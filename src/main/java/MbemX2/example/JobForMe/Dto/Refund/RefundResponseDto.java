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

        @Schema(description = "Date and time when the refund request was reviewed.")
        LocalDateTime reviewedAt

) {
}