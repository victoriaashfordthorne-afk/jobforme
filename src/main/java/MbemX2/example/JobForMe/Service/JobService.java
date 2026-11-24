
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Job.JobCreateRequestDto;
import MbemX2.example.JobForMe.Dto.Job.JobUpdateRequestDto;
import MbemX2.example.JobForMe.Dto.Job.JobResponseDto;
import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Mapper.JobMapper;
import MbemX2.example.JobForMe.Repository.JobRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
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

    public void deleteJob(Long customerId, Long jobId) {

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Job not found."));

        if (!job.getCustomer().getId().equals(customerId)) {
            throw new IllegalArgumentException(
                    "You are not allowed to delete this job."
            );
        }

        job.delete();

        jobRepository.save(job);
    }
}
