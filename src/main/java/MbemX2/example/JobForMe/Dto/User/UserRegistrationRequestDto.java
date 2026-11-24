package MbemX2.example.JobForMe.Dto.User;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Request payload used to register a new JobForMe user.")
public record UserRegistrationRequestDto(

        @NotBlank(message = "Full name is required.")
        @Size(max = 100, message = "Full name cannot exceed 100 characters.")
        @Schema(
                description = "Full name of the user.",
                example = "John Mbarga",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String fullName,

        @NotBlank(message = "Phone number is required.")
        @Pattern(
                regexp = "^\\+[1-9]\\d{7,14}$",
                message = "Enter a valid international phone number, for example +237690123456."
        )
        @Schema(
                description = "Phone number in international format.",
                example = "+237690123456",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String phoneNumber,

        @Email(message = "Enter a valid email address.")
        @Size(max = 150, message = "Email cannot exceed 150 characters.")
        @Schema(
                description = "Optional email address of the user.",
                example = "john@example.com"
        )
        String email

) {
}