package MbemX2.example.JobForMe.Dto.Payment;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(description = "Administrator confirmation of a manual Mobile Money payment, after checking "
        + "the operator statement.")
public record ConfirmPaymentRequestDto(

        @Size(max = 120, message = "Operator transaction ID cannot exceed 100 characters.")
        @Schema(description = "Operator transaction ID as verified on the statement. Optional when the "
                + "provider already submitted it; when it differs, it is recorded as a correction and "
                + "both values stay reserved and audited.",
                example = "OP-EXAMPLE-12345", nullable = true)
        String operatorTransactionId,

        @NotNull(message = "The amount received is required.")
        @DecimalMin(value = "0.01", message = "The amount received must be greater than zero.")
        @Digits(integer = 10, fraction = 2, message = "The amount received must have at most 2 decimals.")
        @Schema(description = "Amount actually received, in XAF. Must equal the payment amount.",
                example = "5000.00", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal amountReceived,

        @Size(max = 500, message = "The note cannot exceed 500 characters.")
        @Schema(description = "Optional note kept with the payment.", nullable = true)
        String note
) {
}
