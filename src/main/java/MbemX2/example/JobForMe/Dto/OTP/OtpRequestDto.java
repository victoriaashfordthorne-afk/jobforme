package MbemX2.example.JobForMe.Dto.OTP;


import MbemX2.example.JobForMe.Dto.OTP.OtpRequestDto;
import MbemX2.example.JobForMe.Dto.OTP.OtpSendResponseDto;
import MbemX2.example.JobForMe.Dto.OTP.OtpVerificationRequestDto;
import MbemX2.example.JobForMe.enums.OtpPurpose;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

@Schema(description = "Request payload used to request a one-time password (OTP).")
public record OtpRequestDto(

        @NotBlank(message = "Phone number is required.")
        @Pattern(
                regexp = "^\\+[1-9]\\d{7,14}$",
                message = "Phone number must be in international format."
        )
        @Schema(
                description = "Phone number in international format.",
                example = "+237690123456"
        )
        String phoneNumber,

        @NotNull(message = "OTP purpose is required.")
        @Schema(
                description = "Purpose for requesting the OTP.",
                example = "REGISTRATION"
        )
        OtpPurpose otpPurpose

) {
}