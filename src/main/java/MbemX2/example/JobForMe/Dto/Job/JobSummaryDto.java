package MbemX2.example.JobForMe.Dto.Job;



import MbemX2.example.JobForMe.Dto.User.UserSummaryDto;
import MbemX2.example.JobForMe.enums.JobCategory;
import MbemX2.example.JobForMe.enums.JobStatus;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "Short summary of a job displayed in marketplace listings.")
public record JobSummaryDto(

        @Schema(description = "Unique identifier of the job.", example = "1")
        Long id,

        @Schema(description = "Customer who published the job.")
        UserSummaryDto customer,

        @Schema(description = "Job title.", example = "Repair a leaking kitchen pipe")
        String title,

        @Schema(description = "Job category.", example = "PLUMBING")
        JobCategory category,

        @Schema(description = "Neighborhood where the work is required.", example = "Bonamoussadi")
        String neighborhood,

        @Schema(description = "Customer's offered budget in XAF.", example = "50000.00")
        BigDecimal budget,

        @Schema(description = "Current job status.", example = "ACTIVE")
        JobStatus status,

        @Schema(description = "URLs of the job photos.")
        List<String> photoUrls,

        @Schema(description = "Date and time when the job was published.")
        LocalDateTime createdAt

) {
}