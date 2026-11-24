package MbemX2.example.JobForMe.Dto.Job;


import MbemX2.example.JobForMe.Dto.User.UserSummaryDto;
import MbemX2.example.JobForMe.enums.JobCategory;
import MbemX2.example.JobForMe.enums.JobStatus;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "Response containing the complete public information about a job.")
public record JobResponseDto(

        @Schema(description = "Unique identifier of the job.", example = "1")
        Long id,

        @Schema(description = "Customer who published the job.")
        UserSummaryDto customer,

        @Schema(description = "Title of the job.", example = "Repair a leaking kitchen pipe")
        String title,

        @Schema(description = "Detailed description of the required work.")
        String description,

        @Schema(description = "Category of the job.", example = "PLUMBING")
        JobCategory category,

        @Schema(description = "Neighborhood where the work is required.", example = "Bonamoussadi")
        String neighborhood,

        @Schema(description = "Preferred date for completing the work.", example = "2026-12-01")
        LocalDate desiredDate,

        @Schema(description = "Customer's offered budget in XAF.", example = "50000.00")
        BigDecimal budget,

        @Schema(description = "Current status of the job.", example = "ACTIVE")
        JobStatus status,

        @Schema(description = "URLs of the photos attached to the job.")
        List<String> photoUrls,

        @Schema(description = "Date and time when the job expires.")
        LocalDateTime expiresAt,

        @Schema(description = "Date and time when the job was published.")
        LocalDateTime createdAt

) {
}
