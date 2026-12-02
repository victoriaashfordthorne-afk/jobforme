package MbemX2.example.JobForMe.Dto.Auth;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "One-time code received by the web app after a Google sign-in.")
public record GoogleCodeExchangeRequestDto(

        @NotBlank(message = "The sign-in code is required.")
        @Size(max = 100, message = "The sign-in code is invalid.")
        @Schema(description = "Code from the redirect to /auth/google/callback. Valid once, for 60 seconds.")
        String code
) {
}
