package MbemX2.example.JobForMe.Dto.User;
import MbemX2.example.JobForMe.enums.AccountStatus;
import MbemX2.example.JobForMe.enums.RoleName;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.Set;

@Schema(description = "User information returned by the JobForMe API.")
public record UserResponseDto(

        @Schema(
                description = "Unique identifier of the user.",
                example = "1"
        )
        Long id,

        @Schema(
                description = "Full name of the user.",
                example = "John Mbarga"
        )
        String fullName,

        @Schema(
                description = "Registered phone number.",
                example = "+237690123456"
        )
        String phoneNumber,

        @Schema(
                description = "Email address of the user.",
                example = "john@example.com"
        )
        String email,

        @Schema(
                description = "URL of the user's profile photo."
        )
        String profilePhoto,

        @Schema(
                description = "Current account status.",
                example = "ACTIVE"
        )
        AccountStatus accountStatus,

        @Schema(
                description = "Roles assigned to the user.",
                example = "[\"CUSTOMER\", \"SERVICE_PROVIDER\"]"
        )
        Set<RoleName> roles,

        @Schema(
                description = "Account creation date."
        )
        LocalDateTime createdAt

) {
}

