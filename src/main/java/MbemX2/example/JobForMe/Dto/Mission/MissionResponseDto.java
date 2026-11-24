
package MbemX2.example.JobForMe.Dto.Mission;

import MbemX2.example.JobForMe.enums.MissionStatus;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Response containing mission information.")
public record MissionResponseDto(

        @Schema(description = "Unique mission identifier.")
        Long id,

        @Schema(description = "ID of the accepted job application.")
        Long applicationId,

        @Schema(description = "Current mission status.")
        MissionStatus missionStatus,

        @Schema(description = "Whether the customer confirmed completion.")
        boolean customerConfirmedCompletion,

        @Schema(description = "Whether the provider confirmed completion.")
        boolean providerConfirmedCompletion,

        @Schema(description = "ID of the user who requested cancellation.")
        Long cancellationRequestedById,

        @Schema(description = "Reason for requesting cancellation.")
        String cancellationReason,

        @Schema(description = "Response to the cancellation request.")
        String cancellationResponse,

        @Schema(description = "ID of the user who reviewed cancellation.")
        Long cancellationReviewedById,

        @Schema(description = "Date and time cancellation was reviewed.")
        LocalDateTime cancellationReviewedAt,

        @Schema(description = "Date and time the mission started.")
        LocalDateTime startedAt,

        @Schema(description = "Date and time the mission was completed.")
        LocalDateTime completedAt,

        @Schema(description = "Date and time the mission was created.")
        LocalDateTime createdAt,

        @Schema(description = "Date and time the mission was last updated.")
        LocalDateTime updatedAt

) {
}
