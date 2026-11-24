package MbemX2.example.JobForMe.Dto.JobDto;



import MbemX2.example.JobForMe.enums.JobCategory;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(description = "Request filters used to search for available jobs.")
public record JobSearchRequestDto(

        @Schema(
                description = "Job category to search for.",
                example = "PLUMBING"
        )
        JobCategory category,

        @Size(max = 100, message = "Neighborhood cannot exceed 100 characters.")
        @Schema(
                description = "Neighborhood where the job is located.",
                example = "Bonamoussadi"
        )
        String neighborhood,

        @DecimalMin(value = "0.0", message = "Minimum budget cannot be negative.")
        @Schema(description = "Minimum job budget in XAF.", example = "5000")
        BigDecimal minBudget,

        @DecimalMin(value = "0.0", message = "Maximum budget cannot be negative.")
        @Schema(description = "Maximum job budget in XAF.", example = "50000")
        BigDecimal maxBudget

) {
}
