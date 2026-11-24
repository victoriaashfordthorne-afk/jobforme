package MbemX2.example.JobForMe.Dto.User;



import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDateTime;

@Schema(description = "Request payload used by an administrator to suspend a user.")
public record UserSuspensionRequestDto(

        @NotBlank(message = "Suspension reason is required.")
        @Schema(description = "Reason for suspending the user.", example = "Violation of platform rules.")
        String reason,

        @Schema(description = "Optional date and time when the suspension ends.",
                example = "2026-12-19T10:00:00")
        LocalDateTime suspensionEndsAt

) {
}
