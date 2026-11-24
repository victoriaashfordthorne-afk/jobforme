package MbemX2.example.JobForMe.Dto.MissionCounsel;



import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Request payload used to approve or reject a mission cancellation.")
public record MissionCancellationReviewRequestDto(

        @NotNull(message = "Cancellation decision is required.")
        @Schema(
                description = "Indicates whether the cancellation request is approved.",
                example = "true"
        )
        Boolean approved,

        @Size(max = 500, message = "Response cannot exceed 500 characters.")
        @Schema(
                description = "Optional explanation of the decision."
        )
        String response

) {
}
