package MbemX2.example.JobForMe.Dto.Rating;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Request payload used to submit a mission rating.")
public record RatingRequestDto(

        @NotNull(message = "Rating score is required.")
        @Min(value = 1, message = "Rating must be at least 1.")
        @Max(value = 5, message = "Rating cannot exceed 5.")
        @Schema(
                description = "Rating score between 1 and 5.",
                example = "5",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        Integer score,

        @Size(max = 500, message = "Comment cannot exceed 500 characters.")
        @Schema(
                description = "Optional comment about the completed mission.",
                example = "Excellent service and very professional."
        )
        String comment

) {
}
