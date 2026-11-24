
package MbemX2.example.JobForMe.Repository;

import MbemX2.example.JobForMe.Entity.Mission;
import MbemX2.example.JobForMe.Entity.Rating;
import MbemX2.example.JobForMe.Entity.User;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RatingRepository extends JpaRepository<Rating, Long> {

    List<Rating> findByMission(Mission mission);

    List<Rating> findByReviewer(User reviewer);

    boolean existsByMissionAndReviewer(Mission mission, User reviewer);
}
