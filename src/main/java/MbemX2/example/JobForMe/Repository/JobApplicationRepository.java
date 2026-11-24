
package MbemX2.example.JobForMe.Repository;

import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.JobApplication;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.enums.ApplicationStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface JobApplicationRepository
        extends JpaRepository<JobApplication, Long> {

    List<JobApplication> findByJob(Job job);

    List<JobApplication> findByProviderProfile(
            ProviderProfile providerProfile);

    List<JobApplication> findByJobAndStatus(
            Job job,
            ApplicationStatus status);

    boolean existsByJobAndProviderProfile(
            Job job,
            ProviderProfile providerProfile);

    long countByJob(Job job);
    long countByJobAndStatus(
            Job job,
            ApplicationStatus status
    );
}
