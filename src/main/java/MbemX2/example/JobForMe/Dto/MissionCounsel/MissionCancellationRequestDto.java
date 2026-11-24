package MbemX2.example.JobForMe.Dto.MissionCounsel;


import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Request payload used to request mission cancellation.")
public record MissionCancellationRequestDto(

        @NotBlank(message = "Cancellation reason is required.")
        @Size(max = 500, message = "Cancellation reason cannot exceed 500 characters.")
        @Schema(
                description = "Reason for requesting mission cancellation.",
                example = "The customer and provider can no longer agree on the work schedule."
        )
        String reason

) {
}
