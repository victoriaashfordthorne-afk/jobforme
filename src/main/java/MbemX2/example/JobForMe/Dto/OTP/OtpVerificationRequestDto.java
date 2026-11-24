package MbemX2.example.JobForMe.Dto.OTP;


import MbemX2.example.JobForMe.enums.OtpPurpose;
import MbemX2.example.JobForMe.Dto.OTP.OtpRequestDto;
import MbemX2.example.JobForMe.Dto.OTP.OtpSendResponseDto;
import MbemX2.example.JobForMe.Dto.OTP.OtpVerificationRequestDto;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

@Schema(description = "Request payload used to verify a one-time password (OTP).")
public record OtpVerificationRequestDto(

        @NotBlank(message = "Phone number is required.")
        @Pattern(
                regexp = "^\\+[1-9]\\d{7,14}$",
                message = "Phone number must be in international format."
        )
        @Schema(
                description = "Phone number associated with the OTP.",
                example = "+237690123456"
        )
        String phoneNumber,

        @NotBlank(message = "OTP code is required.")
        @Pattern(
                regexp = "^\\d{6}$",
                message = "OTP code must contain exactly 6 digits."
        )
        @Schema(
                description = "Six-digit OTP received by the user.",
                example = "482193"
        )
        String otpCode,

        @NotNull(message = "OTP purpose is required.")
        @Schema(
                description = "Purpose for which the OTP was requested.",
                example = "REGISTRATION"
        )
        OtpPurpose otpPurpose

) {
}