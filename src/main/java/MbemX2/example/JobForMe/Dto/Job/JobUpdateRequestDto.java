package MbemX2.example.JobForMe.Dto.Job;




import MbemX2.example.JobForMe.enums.JobCategory;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(description = "Request payload used by a customer to update an existing job.")
public record JobUpdateRequestDto(

        @NotBlank(message = "Job title is required.")
        @Size(max = 50, message = "Job title cannot exceed 50 characters.")
        String title,

        @NotBlank(message = "Job description is required.")
        String description,

        @NotNull(message = "Job category is required.")
        JobCategory category,

        @NotBlank(message = "Neighborhood is required.")
        @Size(max = 100, message = "Neighborhood cannot exceed 100 characters.")
        String neighborhood,

        LocalDate desiredDate,

        @NotNull(message = "Job budget is required.")
        @DecimalMin(value = "1.0", message = "Budget must be greater than zero.")
        BigDecimal budget

) {}
