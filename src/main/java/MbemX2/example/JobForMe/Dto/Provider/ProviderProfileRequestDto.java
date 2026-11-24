package MbemX2.example.JobForMe.Dto.Provider;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.Set;

@Schema(description = "Request payload used to create or update a service-provider profile.")
public record ProviderProfileRequestDto(

        @NotBlank(message = "Neighborhood is required.")
        @Size(max = 100, message = "Neighborhood cannot exceed 100 characters.")
        @Schema(
                description = "Neighborhood where the provider offers services.",
                example = "Bonamoussadi",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String neighborhood,

        @NotEmpty(message = "At least one skill is required.")
        @Size(max = 12, message = "You cannot select more than 12 skills.")
        @Schema(
                description = "Services the provider is qualified to perform.",
                example = "[\"PLUMBING\", \"ELECTRICITY\"]",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        Set<String> skills

) {
}
