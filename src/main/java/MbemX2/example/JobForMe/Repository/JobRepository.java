
package MbemX2.example.JobForMe.Repository;

import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.enums.JobCategory;
import MbemX2.example.JobForMe.enums.JobStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface JobRepository extends JpaRepository<Job, Long> {

    List<Job> findByCustomer(User customer);

    List<Job> findByCategory(JobCategory category);

    List<Job> findByStatus(JobStatus status);

    List<Job> findByNeighborhoodIgnoreCase(String neighborhood);

    List<Job> findByCustomerAndStatus(User customer, JobStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT j FROM Job j WHERE j.id = :jobId")
    Optional<Job> findByIdForUpdate(@Param("jobId") Long jobId);
}
