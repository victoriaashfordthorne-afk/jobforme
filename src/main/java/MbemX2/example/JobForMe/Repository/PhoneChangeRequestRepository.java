
package MbemX2.example.JobForMe.Repository;

import MbemX2.example.JobForMe.Entity.PhoneChangeRequest;
import MbemX2.example.JobForMe.Entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PhoneChangeRequestRepository
        extends JpaRepository<PhoneChangeRequest, Long> {

    List<PhoneChangeRequest> findByUserOrderByCreatedAtDesc(User user);

    List<PhoneChangeRequest> findByStatus(String status);

    boolean existsByNewPhoneNumberAndStatus(
            String newPhoneNumber,
            String status
    );
}
