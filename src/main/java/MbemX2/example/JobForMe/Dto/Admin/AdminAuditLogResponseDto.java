package MbemX2.example.JobForMe.Dto.Admin;



import MbemX2.example.JobForMe.Dto.User.UserSummaryDto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Response containing details of an administrative action.")
public record AdminAuditLogResponseDto(

        @Schema(description = "Unique identifier of the audit log.")
        Long id,

        @Schema(description = "Administrator who performed the action.")
        UserSummaryDto admin,

        @Schema(description = "Type of action performed.", example = "SUSPEND_USER")
        String action,

        @Schema(description = "Type of resource affected.", example = "USER")
        String targetType,

        @Schema(description = "Identifier of the affected resource.", example = "15")
        Long targetId,

        @Schema(description = "Additional details about the action.")
        String description,

        @Schema(description = "IP address from which the action was performed.")
        String ipAddress,

        @Schema(description = "Date and time when the action occurred.")
        LocalDateTime createdAt

) {
}
