package MbemX2.example.JobForMe.Dto.Job;


import MbemX2.example.JobForMe.enums.JobCategory;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(description = "Request payload used by a customer to publish a new job.")
public record JobCreateRequestDto(

        @NotBlank(message = "Job title is required.")
        @Size(max = 50, message = "Job title cannot exceed 50 characters.")
        @Schema(
                description = "Short title describing the required work.",
                example = "Repair a leaking kitchen pipe",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String title,

        @NotBlank(message = "Job description is required.")
        @Schema(
                description = "Detailed description of the work required.",
                example = "I need a plumber to repair a leaking pipe in my kitchen.",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String description,

        @NotNull(message = "Job category is required.")
        @Schema(
                description = "Category of the job.",
                example = "PLUMBING",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        JobCategory category,

        @NotBlank(message = "Neighborhood is required.")
        @Size(max = 100, message = "Neighborhood cannot exceed 100 characters.")
        @Schema(
                description = "Neighborhood where the work is required.",
                example = "Bonamoussadi",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String neighborhood,

        @Schema(
                description = "Preferred date for completing the work.",
                example = "2026-12-01"
        )
        LocalDate desiredDate,

        @NotNull(message = "Job budget is required.")
        @DecimalMin(value = "1.0", message = "Budget must be greater than zero.")
        @Schema(
                description = "Customer's offered budget in XAF.",
                example = "50000.00",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        BigDecimal budget

) {
}
