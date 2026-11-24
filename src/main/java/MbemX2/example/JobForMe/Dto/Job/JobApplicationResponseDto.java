package MbemX2.example.JobForMe.Dto.Job;


import MbemX2.example.JobForMe.Dto.Provider.ProviderSummaryDto;
import MbemX2.example.JobForMe.Dto.User.UserSummaryDto;
import MbemX2.example.JobForMe.enums.ApplicationStatus;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Response containing information about a job application.")
public record JobApplicationResponseDto(

        @Schema(description = "Unique identifier of the application.", example = "1")
        Long id,

        @Schema(description = "Job associated with the application.")
        JobSummaryDto job,

        @Schema(description = "Provider who submitted the application.")
        ProviderSummaryDto provider,

        @Schema(description = "Optional message submitted by the provider.")
        String message,

        @Schema(description = "Current application status.", example = "PENDING")
        ApplicationStatus status,

        @Schema(description = "Date and time when the application was submitted.")
        LocalDateTime appliedAt,

        @Schema(description = "Date and time when the application was last updated.")
        LocalDateTime updatedAt

) {
}
