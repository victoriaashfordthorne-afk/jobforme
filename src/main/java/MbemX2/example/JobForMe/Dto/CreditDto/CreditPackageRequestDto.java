package MbemX2.example.JobForMe.Dto.CreditDto;



import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(description = "Request payload used by an administrator to create or update a credit package.")
public record CreditPackageRequestDto(

        @NotBlank(message = "Package name is required.")
        @Size(max = 100, message = "Package name cannot exceed 100 characters.")
        @Schema(description = "Name of the credit package.", example = "Starter Package")
        String name,

        // Required: the credit_packages.description column is NOT NULL.
        @NotBlank(message = "Package description is required.")
        @Size(max = 500, message = "Description cannot exceed 500 characters.")
        @Schema(description = "Description of the credit package.",
                example = "A package containing 10 application credits.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        String description,

        @NotNull(message = "Credit quantity is required.")
        @Positive(message = "Credit quantity must be greater than zero.")
        @Schema(description = "Number of credits included in the package.", example = "10")
        Integer creditQuantity,

        @NotNull(message = "Package price is required.")
        @DecimalMin(value = "1.0", message = "Package price must be greater than zero.")
        @Schema(description = "Package price in XAF.", example = "5000.00")
        BigDecimal price,

        @NotNull(message = "Package active status is required.")
        @Schema(description = "Indicates whether the package is available for purchase.", example = "true")
        Boolean active

) {
}
