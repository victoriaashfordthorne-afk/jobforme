package MbemX2.example.JobForMe.Dto.Refund;



import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Request payload used to submit a payment refund request.")
public record RefundRequestDto(

        @NotNull(message = "Payment ID is required.")
        @Schema(
                description = "ID of the payment for which a refund is requested.",
                example = "1",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        Long paymentId,

        @NotBlank(message = "Refund reason is required.")
        @Size(max = 500, message = "Refund reason cannot exceed 500 characters.")
        @Schema(
                description = "Reason for requesting the refund.",
                example = "I made this payment by mistake.",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String reason

) {
}
