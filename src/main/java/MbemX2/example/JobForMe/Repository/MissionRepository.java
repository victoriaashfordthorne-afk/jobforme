
package MbemX2.example.JobForMe.Repository;

import MbemX2.example.JobForMe.Entity.JobApplication;
import MbemX2.example.JobForMe.Entity.Mission;
import MbemX2.example.JobForMe.enums.MissionStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MissionRepository extends JpaRepository<Mission, Long> {

    Optional<Mission> findByApplication(JobApplication application);

    List<Mission> findByMissionStatus(MissionStatus missionStatus);

    boolean existsByApplication(JobApplication application);
}
