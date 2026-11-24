package MbemX2.example.JobForMe.Mapper;




import MbemX2.example.JobForMe.Entity.OtpVerification;

import java.time.LocalDateTime;

public class OtpVerificationMapper {

    private OtpVerificationMapper() {
    }

    public static LocalDateTime getExpiryTime(OtpVerification otp) {

        if (otp == null) {
            return null;
        }

        return otp.getExpiresAt();
    }
}

