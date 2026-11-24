package MbemX2.example.JobForMe.Dto.Payment;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Administrator rejection of a manual Mobile Money payment. No credits are added.")
public record RejectPaymentRequestDto(

        @NotBlank(message = "A rejection reason is required.")
        @Size(min = 5, max = 500, message = "The rejection reason must contain 5 to 500 characters.")
        @Schema(description = "Reason shown to the provider.",
                example = "No payment with this transaction ID was found on the statement.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        String reason
) {
}
