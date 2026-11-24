package MbemX2.example.JobForMe.Dto.Payment;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Operator transaction ID that the provider received from MTN Mobile Money or "
        + "Orange Money after paying. It is normalised (spaces removed, upper case) and then must "
        + "contain 4 to 100 letters, digits or . - _ / characters.")
public record PaymentProofRequestDto(

        @NotBlank(message = "Operator transaction ID is required.")
        @Size(max = 120, message = "Operator transaction ID cannot exceed 100 characters.")
        @Schema(description = "Transaction ID shown in the operator's confirmation message.",
                example = "OP-EXAMPLE-12345",
                requiredMode = Schema.RequiredMode.REQUIRED)
        String operatorTransactionId
) {
}
