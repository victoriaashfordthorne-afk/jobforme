package MbemX2.example.JobForMe.Dto.Rating;



import MbemX2.example.JobForMe.Dto.User.UserSummaryDto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Response containing information about a mission rating.")
public record RatingResponseDto(

        @Schema(description = "Unique identifier of the rating.", example = "1")
        Long id,

        @Schema(description = "User who submitted the rating.")
        UserSummaryDto reviewer,

        @Schema(description = "Rating score between 1 and 5.", example = "5")
        Integer score,

        @Schema(description = "Optional review comment.")
        String comment,

        @Schema(description = "Date and time when the rating was submitted.")
        LocalDateTime createdAt

) {
}
