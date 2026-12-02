
package MbemX2.example.JobForMe.Repository;

import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.RefundRequest;
import MbemX2.example.JobForMe.enums.RefundStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RefundRequestRepository
        extends JpaRepository<RefundRequest, Long> {

    List<RefundRequest> findByProviderProfileOrderByCreatedAtDesc(
            ProviderProfile providerProfile
    );

    List<RefundRequest> findByRefundStatus(RefundStatus refundStatus);

    boolean existsByPayment(Payment payment);

    /** Reads the refund request with a row lock (SELECT ... FOR UPDATE) for any decision. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RefundRequest r WHERE r.id = :id")
    Optional<RefundRequest> findByIdForUpdate(@Param("id") Long id);
}
