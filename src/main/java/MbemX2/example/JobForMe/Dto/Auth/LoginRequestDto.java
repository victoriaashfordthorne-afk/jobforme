
package MbemX2.example.JobForMe.Dto.Auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Request payload used to authenticate an existing user with email and password.")
public record LoginRequestDto(

        @NotBlank(message = "Email address is required.")
        @Email(message = "Please provide a valid email address.")
        @Schema(
                description = "Registered email address.",
                example = "john@example.com"
        )
        String email,

        @NotBlank(message = "Password is required.")
        @Size(max = 72, message = "Password cannot exceed 72 characters.")
        @Schema(
                description = "Account password.",
                example = "********",
                accessMode = Schema.AccessMode.WRITE_ONLY
        )
        String password

) {
}
