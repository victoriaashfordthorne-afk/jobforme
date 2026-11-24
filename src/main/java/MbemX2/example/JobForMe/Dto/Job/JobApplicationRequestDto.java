package MbemX2.example.JobForMe.Dto.Job;


import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "Request payload used by a service provider to apply for a job.")
public record JobApplicationRequestDto(

        @Size(max = 200, message = "Application message cannot exceed 200 characters.")
        @Schema(
                description = "Optional message explaining why the provider is suitable for the job.",
                example = "I have five years of plumbing experience."
        )
        String message

) {
}
