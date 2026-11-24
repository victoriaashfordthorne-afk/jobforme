
package MbemX2.example.JobForMe.Repository;

import MbemX2.example.JobForMe.Entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    // Find a user using their phone number.
    Optional<User> findByPhoneNumber(String phoneNumber);

    // Check whether a phone number is already registered.
    boolean existsByPhoneNumber(String phoneNumber);

    // Find a user using their email address, ignoring letter case.
    Optional<User> findByEmailIgnoreCase(String email);

    // Check whether an email address is already registered.
    boolean existsByEmailIgnoreCase(String email);

    // Find a user using their unique Google account identifier.
    Optional<User> findByGoogleSubject(String googleSubject);
}
