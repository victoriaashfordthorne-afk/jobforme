package MbemX2.example.JobForMe.Dto.MissionCounsel;



import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Request payload used by a mission participant to confirm mission completion.")
public record MissionCompletionConfirmationRequestDto(

        @NotNull(message = "Completion confirmation is required.")
        @Schema(
                description = "Indicates whether the participant confirms successful mission completion.",
                example = "true"
        )
        Boolean confirmed

) {
}
