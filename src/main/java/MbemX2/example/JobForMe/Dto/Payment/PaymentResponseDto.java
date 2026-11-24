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
        LocalDateTime createdAt

) {
}
