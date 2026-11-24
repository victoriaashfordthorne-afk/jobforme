
package MbemX2.example.JobForMe.Dto.Auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Request payload used to register a new JobForMe account.")
public record RegistrationRequestDto(

        @NotBlank(message = "Full name is required.")
        @Size(max = 100, message = "Full name cannot exceed 100 characters.")
        @Schema(
                description = "Full name of the new user.",
                example = "John Mbarga",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String fullName,

        @NotBlank(message = "Email address is required.")
        @Email(message = "Please provide a valid email address.")
        @Size(max = 150, message = "Email cannot exceed 150 characters.")
        @Schema(
                description = "Unique email address used for login and password recovery.",
                example = "john@example.com",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String email,

        @NotBlank(message = "Password is required.")
        @Size(
                min = 8,
                max = 72,
                message = "Password must contain between 8 and 72 characters."
        )
        @Schema(
                description = "Account password. Must contain at least 8 characters.",
                example = "********",
                accessMode = Schema.AccessMode.WRITE_ONLY,
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String password,

        @NotBlank(message = "Phone number is required.")
        @Pattern(
                regexp = "^\\+[1-9]\\d{7,14}$",
                message = "Phone number must be in international format."
        )
        @Schema(
                description = "Phone number verified through OTP.",
                example = "+237690123456",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String phoneNumber,

        @NotBlank(message = "OTP code is required.")
        @Pattern(
                regexp = "^\\d{6}$",
                message = "OTP code must contain exactly 6 digits."
        )
        @Schema(
                description = "Six-digit registration OTP.",
                example = "482193",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String otpCode

) {}
