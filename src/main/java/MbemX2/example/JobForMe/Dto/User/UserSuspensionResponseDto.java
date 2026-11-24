package MbemX2.example.JobForMe.Dto.User;




import MbemX2.example.JobForMe.Dto.User.UserSummaryDto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Response containing information about a user suspension.")
public record UserSuspensionResponseDto(

        @Schema(description = "Unique suspension record identifier.")
        Long id,

        @Schema(description = "User whose account was suspended.")
        UserSummaryDto user,

        @Schema(description = "Administrator who suspended the account.")
        UserSummaryDto admin,

        @Schema(description = "Reason for the suspension.")
        String reason,

        @Schema(description = "Date and time when the suspension started.")
        LocalDateTime suspendedAt,

        @Schema(description = "Scheduled end of the suspension.")
        LocalDateTime suspensionEndsAt,

        @Schema(description = "Date and time when the account was reactivated.")
        LocalDateTime reactivatedAt,

        @Schema(description = "Indicates whether the suspension is active.")
        Boolean active

) {
}
