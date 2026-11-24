package MbemX2.example.JobForMe.Repository;

import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Entity.UserSuspension;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserSuspensionRepository
        extends JpaRepository<UserSuspension, Long> {

    List<UserSuspension> findByUserOrderBySuspendedAtDesc(User user);

    List<UserSuspension> findByActiveTrue();

    Optional<UserSuspension>
    findTopByUserAndActiveTrueOrderBySuspendedAtDesc(User user);
}