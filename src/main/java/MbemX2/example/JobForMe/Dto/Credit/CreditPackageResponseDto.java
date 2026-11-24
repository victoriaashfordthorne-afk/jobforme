package MbemX2.example.JobForMe.Dto.Credit;


import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "Response containing information about an available credit package.")
public record CreditPackageResponseDto(

        @Schema(description = "Unique identifier of the package.", example = "1")
        Long id,

        @Schema(description = "Name of the credit package.", example = "Starter Package")
        String name,

        @Schema(description = "Description of the package.")
        String description,

        @Schema(description = "Number of credits included.", example = "10")
        Integer creditQuantity,

        @Schema(description = "Package price in XAF.", example = "5000.00")
        BigDecimal price,

        @Schema(description = "Indicates whether the package is available for purchase.", example = "true")
        Boolean active,

        @Schema(description = "Date and time when the package was created.")
        LocalDateTime createdAt

) {
}
