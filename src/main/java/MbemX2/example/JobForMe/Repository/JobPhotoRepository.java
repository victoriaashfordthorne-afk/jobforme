
package MbemX2.example.JobForMe.Repository;

import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.JobPhoto;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface JobPhotoRepository extends JpaRepository<JobPhoto, Long> {

    List<JobPhoto> findByJob(Job job);

    long countByJob(Job job);

    void deleteByJob(Job job);
}
