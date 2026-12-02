package MbemX2.example.JobForMe.Dto.Admin;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Reason given by an administrator for removing a job.")
public record DeleteJobRequestDto(

        @NotBlank(message = "A reason for deleting the job is required.")
        @Size(max = 500, message = "The reason cannot exceed 500 characters.")
        @Schema(description = "Why the job is removed. Recorded in the audit log.",
                example = "Fraudulent job offer.")
        String reason
) {
}
