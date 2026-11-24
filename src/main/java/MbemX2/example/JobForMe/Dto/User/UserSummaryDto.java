package MbemX2.example.JobForMe.Dto.User;


import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Short public information about a JobForMe user.")
public record UserSummaryDto(

        @Schema(description = "User ID.", example = "1")
        Long id,

        @Schema(description = "User's full name.", example = "John Mbarga")
        String fullName,

        @Schema(description = "URL of the user's profile photo.")
        String profilePhoto

) {
}