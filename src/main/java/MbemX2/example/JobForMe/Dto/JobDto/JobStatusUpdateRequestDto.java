package MbemX2.example.JobForMe.Dto.JobDto;



import MbemX2.example.JobForMe.enums.JobStatus;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Request payload used to update a job's status.")
public record JobStatusUpdateRequestDto(

        @NotNull(message = "Job status is required.")
        @Schema(
                description = "New status requested for the job.",
                example = "SUSPENDED"
        )
        JobStatus status

) {
}
