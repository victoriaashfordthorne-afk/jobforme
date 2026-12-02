package MbemX2.example.JobForMe.Dto.Auth;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Password of the existing JobForMe account, to prove ownership before linking Google.")
public record GoogleLinkRequestDto(

        @NotBlank(message = "Password is required.")
        @Size(max = 72, message = "Incorrect password.")
        @Schema(description = "The existing account's JobForMe password.")
        String password
) {
}
