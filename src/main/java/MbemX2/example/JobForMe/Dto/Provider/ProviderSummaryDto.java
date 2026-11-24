package MbemX2.example.JobForMe.Dto.Provider;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Set;

@Schema(description = "Brief public information about a service provider.")
public record ProviderSummaryDto(

        @Schema(
                description = "Unique provider profile identifier.",
                example = "1"
        )
        Long id,

        @Schema(
                description = "Provider's full name.",
                example = "John Mbarga"
        )
        String fullName,

        @Schema(
                description = "URL of the provider's profile photo."
        )
        String profilePhoto,

        @Schema(
                description = "Provider's neighborhood.",
                example = "Bonamoussadi"
        )
        String neighborhood,

        @Schema(
                description = "Services offered by the provider.",
                example = "[\"PLUMBING\", \"ELECTRICITY\"]"
        )
        Set<String> skills

) {
}
