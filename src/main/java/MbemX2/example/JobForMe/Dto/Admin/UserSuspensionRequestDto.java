package MbemX2.example.JobForMe.Dto.Admin;



import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Request payload used by an administrator to suspend a user account.")
public record UserSuspensionRequestDto(

        @NotBlank(message = "Suspension reason is required.")
        @Size(max = 500, message = "Suspension reason cannot exceed 500 characters.")
        @Schema(
                description = "Reason why the user account is being suspended.",
                example = "Repeated violation of platform rules."
        )
        String reason,

        @Schema(
                description = "Optional date and time when the suspension should end."
        )
        java.time.LocalDateTime suspensionEndsAt

) {
}
