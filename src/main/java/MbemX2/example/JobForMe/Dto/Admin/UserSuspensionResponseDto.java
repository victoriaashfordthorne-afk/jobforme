package MbemX2.example.JobForMe.Dto.Admin;



import MbemX2.example.JobForMe.Dto.User.UserSummaryDto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Response containing information about a user account suspension.")
public record UserSuspensionResponseDto(

        @Schema(description = "Unique identifier of the suspension.")
        Long id,

        @Schema(description = "User whose account was suspended.")
        UserSummaryDto user,

        @Schema(description = "Reason for the suspension.")
        String reason,

        @Schema(description = "Administrator who issued the suspension.")
        UserSummaryDto admin,

        @Schema(description = "Date and time when the suspension started.")
        LocalDateTime suspendedAt,

        @Schema(description = "Scheduled end date of the suspension, if temporary.")
        LocalDateTime suspensionEndsAt,

        @Schema(description = "Date and time when the account was reactivated.")
        LocalDateTime reactivatedAt,

        @Schema(description = "Indicates whether the suspension is still active.")
        Boolean active

) {
}
