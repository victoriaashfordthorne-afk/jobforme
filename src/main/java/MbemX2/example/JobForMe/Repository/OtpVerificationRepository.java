
package MbemX2.example.JobForMe.Repository;

import MbemX2.example.JobForMe.Entity.OtpVerification;
import MbemX2.example.JobForMe.enums.OtpPurpose;
import MbemX2.example.JobForMe.enums.OtpStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OtpVerificationRepository
        extends JpaRepository<OtpVerification, Long> {

    Optional<OtpVerification>
    findTopByPhoneNumberAndOtpPurposeAndOtpStatusOrderByCreatedAtDesc(
            String phoneNumber,
            OtpPurpose otpPurpose,
            OtpStatus otpStatus
    );

    List<OtpVerification> findByPhoneNumberAndOtpPurposeOrderByCreatedAtDesc(
            String phoneNumber,
            OtpPurpose otpPurpose
    );
}
