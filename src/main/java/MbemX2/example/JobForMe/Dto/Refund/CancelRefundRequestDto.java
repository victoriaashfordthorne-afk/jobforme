package MbemX2.example.JobForMe.Dto.Refund;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Cancellation of an approved refund before any money was sent.")
public record CancelRefundRequestDto(

        @NotBlank(message = "A reason for cancelling the refund is required.")
        @Size(max = 1000, message = "The cancellation reason cannot exceed 1000 characters.")
        @Schema(description = "Reason shown to the provider.",
                example = "The refund could not be sent to this Mobile Money number.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        String reason
) {
}
