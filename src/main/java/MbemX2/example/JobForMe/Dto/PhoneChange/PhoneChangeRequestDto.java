package MbemX2.example.JobForMe.Dto.PhoneChange;



import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

@Schema(description = "Request payload used to request a phone number change.")
public record PhoneChangeRequestDto(

        @NotBlank(message = "New phone number is required.")
        @Pattern(
                regexp = "^\\+[1-9]\\d{7,14}$",
                message = "Phone number must be in international format."
        )
        @Schema(
                description = "New phone number in international format.",
                example = "+237690123456"
        )
        String newPhoneNumber

) {
}
