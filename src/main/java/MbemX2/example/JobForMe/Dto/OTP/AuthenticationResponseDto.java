package MbemX2.example.JobForMe.Dto.OTP;


import MbemX2.example.JobForMe.Dto.User.UserResponseDto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Response returned after successful user authentication.")
public record AuthenticationResponseDto(

        @Schema(
                description = "JWT access token used to authenticate API requests."
        )
        String accessToken,

        @Schema(
                description = "Type of authentication token.",
                example = "Bearer"
        )
        String tokenType,

        @Schema(
                description = "Token validity duration in seconds.",
                example = "604800"
        )
        Long expiresIn,

        @Schema(
                description = "Authenticated user's profile information."
        )
        UserResponseDto user

) {
}