package MbemX2.example.JobForMe.Dto.Auth;




import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Set;

@Schema(description = "Response returned after successful user authentication.")
public record AuthenticationResponseDto(

        @Schema(description = "JWT access token.")
        String accessToken,

        @Schema(description = "Authentication scheme.", example = "Bearer")
        String tokenType,

        @Schema(description = "Token validity duration in milliseconds.", example = "604800000")
        long expiresIn,

        @Schema(description = "Authenticated user's ID.")
        Long userId,

        @Schema(description = "User's full name.")
        String fullName,

        @Schema(description = "User's phone number.")
        String phoneNumber,

        @Schema(description = "User's email address.")
        String email,

        @Schema(description = "Roles assigned to the user.")
        Set<String> roles

) {}
