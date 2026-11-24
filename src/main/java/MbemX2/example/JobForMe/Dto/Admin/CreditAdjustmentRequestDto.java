package MbemX2.example.JobForMe.Dto.Admin;



import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;

@Schema(description = "Request payload used by an administrator to adjust a provider's credit balance.")
public record CreditAdjustmentRequestDto(

        @NotNull(message = "Credit amount is required.")
        @Positive(message = "Credit amount must be greater than zero.")
        @Schema(
                description = "Number of credits to adjust.",
                example = "5"
        )
        Integer amount,

        @NotNull(message = "Adjustment direction is required.")
        @Schema(
                description = "Whether credits should be added or deducted.",
                example = "true"
        )
        Boolean addCredits,

        @NotBlank(message = "Adjustment reason is required.")
        @Size(max = 500, message = "Reason cannot exceed 500 characters.")
        @Schema(
                description = "Reason for the credit adjustment.",
                example = "Promotional credits awarded by the administrator."
        )
        String reason

) {
}
