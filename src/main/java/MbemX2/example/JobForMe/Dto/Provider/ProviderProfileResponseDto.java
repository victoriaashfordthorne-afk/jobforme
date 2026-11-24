package MbemX2.example.JobForMe.Dto.Provider;


import MbemX2.example.JobForMe.enums.ProviderStatus;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.Set;

@Schema(description = "Service-provider profile information returned by the JobForMe API.")
public record ProviderProfileResponseDto(

        @Schema(
                description = "Unique provider profile identifier.",
                example = "1"
        )
        Long id,

        @Schema(
                description = "Identifier of the user who owns this profile.",
                example = "10"
        )
        Long userId,

        @Schema(
                description = "Provider's neighborhood.",
                example = "Bonamoussadi"
        )
        String neighborhood,

        @Schema(
                description = "Services the provider can perform.",
                example = "[\"PLUMBING\", \"ELECTRICITY\"]"
        )
        Set<String> skills,

        @Schema(
                description = "Current activation status of the provider.",
                example = "ACTIVE"
        )
        ProviderStatus providerStatus,

        @Schema(
                description = "Available credit balance.",
                example = "5"
        )
        Integer creditsBalance,

        @Schema(
                description = "Date the provider profile was created."
        )
        LocalDateTime createdAt

) {
}
