
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Job.JobCreateRequestDto;
import MbemX2.example.JobForMe.Dto.Job.JobUpdateRequestDto;
import MbemX2.example.JobForMe.Dto.Job.JobResponseDto;
import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Mapper.JobMapper;
import MbemX2.example.JobForMe.Repository.JobApplicationRepository;
import MbemX2.example.JobForMe.Repository.JobRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.ApplicationStatus;
import MbemX2.example.JobForMe.enums.JobStatus;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class JobService {

    private final JobRepository jobRepository;
    private final UserRepository userRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final ApplicationRefundService applicationRefundService;

    public JobResponseDto createJob(
            Long customerId,
            JobCreateRequestDto request) {

        User customer = userRepository.findById(customerId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Customer not found."));

        Job job = Job.create(
                customer,
                request.title(),
                request.description(),
                request.category(),
                request.neighborhood(),
                request.desiredDate(),
                request.budget()
        );

        Job savedJob = jobRepository.save(job);

        return JobMapper.toResponseDto(savedJob);
    }

    @Transactional(readOnly = true)
    public JobResponseDto getJobById(Long jobId) {

        Job job = jobRepository.findById(jobId)
                .filter(j -> j.getStatus() == JobStatus.ACTIVE)
                .orElseThrow(() ->
                        new IllegalArgumentException("Active job not found."));

        return JobMapper.toResponseDto(job);
    }

    @Transactional(readOnly = true)
    public List<JobResponseDto> getAllJobs() {

        return jobRepository.findByStatus(JobStatus.ACTIVE)
                .stream()
                .map(JobMapper::toResponseDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<JobResponseDto> getJobsByCustomer(Long customerId) {

        User customer = userRepository.findById(customerId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Customer not found."));

        return jobRepository.findByCustomer(customer)
                .stream()
                .map(JobMapper::toResponseDto)
                .toList();
    }

    public JobResponseDto updateJob(
            Long customerId,
            Long jobId,
            JobUpdateRequestDto request) {

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Job not found."));

        if (!job.getCustomer().getId().equals(customerId)) {
            throw new IllegalArgumentException(
                    "You are not allowed to update this job."
            );
        }

        job.updateDetails(
                request.title(),
                request.description(),
                request.category(),
                request.neighborhood(),
                request.desiredDate(),
                request.budget()
        );

        return JobMapper.toResponseDto(jobRepository.save(job));
    }

    /**
     * Soft-deletes the customer's job and gives back the credits of every pending application
     * (rule RG-C11). Refused (409) when a provider has already been accepted for the job.
     */
    public void deleteJob(Long customerId, Long jobId) {

        // Lock the job so no application or acceptance can happen during the deletion.
        Job job = jobRepository.findByIdForUpdate(jobId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Job not found."));

        if (!job.getCustomer().getId().equals(customerId)) {
            throw new IllegalArgumentException(
                    "You are not allowed to delete this job."
            );
        }

        ensureNoAcceptedApplication(job);

        job.delete();

        jobRepository.save(job);

        applicationRefundService.refundPendingApplications(job);
    }

    /** Shared with the administrator deletion. */
    void ensureNoAcceptedApplication(Job job) {

        if (jobApplicationRepository.countByJobAndStatus(job, ApplicationStatus.ACCEPTED) > 0) {
            throw new IllegalStateException(
                    "This job has an accepted provider and cannot be deleted.");
        }
    }
}
