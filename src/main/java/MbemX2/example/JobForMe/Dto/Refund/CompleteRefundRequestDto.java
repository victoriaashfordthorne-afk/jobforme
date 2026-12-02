package MbemX2.example.JobForMe.Dto.Refund;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(description = "Administrator record that the money of an approved refund was actually sent "
        + "back to the provider by MTN Mobile Money or Orange Money. Only then are the purchased "
        + "credits reversed. Refunds are full and in XAF only.")
public record CompleteRefundRequestDto(

        @NotBlank(message = "The refund operator transaction ID is required.")
        @Size(max = 120, message = "The refund operator transaction ID cannot exceed 100 characters.")
        @Schema(description = "Operator transaction ID of the money sent back. Normalised (spaces removed, "
                + "upper case), then 4 to 100 letters, digits or . - _ / characters. It is reserved "
                + "permanently for the payment's method and can never be used as payment proof.",
                example = "OP-REFUND-EXAMPLE-1", requiredMode = Schema.RequiredMode.REQUIRED)
        String refundOperatorTransactionId,

        @NotNull(message = "The amount refunded is required.")
        @DecimalMin(value = "0.01", message = "The amount refunded must be greater than zero.")
        @Digits(integer = 10, fraction = 2, message = "The amount refunded must have at most 2 decimals.")
        @Schema(description = "Amount sent back. Must equal the payment amount (partial refunds are not supported).",
                example = "5000.00", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal amountRefunded,

        @NotBlank(message = "The currency is required.")
        @Pattern(regexp = "^[A-Za-z]{3}$", message = "The currency must be a 3-letter code.")
        @Schema(description = "Currency of the amount sent back. Must be XAF, the platform's only currency.",
                example = "XAF", requiredMode = Schema.RequiredMode.REQUIRED)
        String currency,

        @Size(max = 1000, message = "The note cannot exceed 1000 characters.")
        @Schema(description = "Optional note kept with the completed refund.", nullable = true)
        String note
) {
}
