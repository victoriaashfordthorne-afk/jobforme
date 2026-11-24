package MbemX2.example.JobForMe.Dto.User;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Request payload used to update a user's editable profile information.")
public record UserProfileUpdateRequestDto(

        @NotBlank(message = "Full name is required.")
        @Size(max = 100, message = "Full name cannot exceed 100 characters.")
        @Schema(
                description = "Updated full name of the user.",
                example = "John Mbarga"
        )
        String fullName,

        @Email(message = "Enter a valid email address.")
        @Size(max = 150, message = "Email cannot exceed 150 characters.")
        @Schema(
                description = "Updated email address.",
                example = "john@example.com"
        )
        String email,

        @Size(max = 1000, message = "Profile photo URL cannot exceed 1000 characters.")
        @Schema(
                description = "Secure URL of the user's profile photo.",
                example = "https://res.cloudinary.com/demo/image/upload/profile.jpg"
        )
        String profilePhoto

) {
}
