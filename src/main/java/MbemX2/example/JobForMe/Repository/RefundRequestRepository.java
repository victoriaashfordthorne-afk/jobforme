
package MbemX2.example.JobForMe.Repository;

import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.RefundRequest;
import MbemX2.example.JobForMe.enums.RefundStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RefundRequestRepository
        extends JpaRepository<RefundRequest, Long> {

    List<RefundRequest> findByProviderProfileOrderByCreatedAtDesc(
            ProviderProfile providerProfile
    );

    List<RefundRequest> findByRefundStatus(RefundStatus refundStatus);

    boolean existsByPayment(Payment payment);
}
