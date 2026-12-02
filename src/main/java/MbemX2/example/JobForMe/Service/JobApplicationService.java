
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Job.JobApplicationRequestDto;
import MbemX2.example.JobForMe.Dto.Job.JobApplicationResponseDto;
import MbemX2.example.JobForMe.Entity.CreditTransaction;
import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.JobApplication;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Mapper.JobApplicationMapper;
import MbemX2.example.JobForMe.Repository.CreditTransactionRepository;
import MbemX2.example.JobForMe.Repository.JobApplicationRepository;
import MbemX2.example.JobForMe.Repository.JobRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.ApplicationStatus;
import MbemX2.example.JobForMe.enums.JobStatus;
import MbemX2.example.JobForMe.enums.ProviderStatus;
import MbemX2.example.JobForMe.enums.TransactionType;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class JobApplicationService {

    private static final int APPLICATION_CREDIT_COST = 1;

    private final JobApplicationRepository jobApplicationRepository;
    private final JobRepository jobRepository;
    private final ProviderProfileRepository providerProfileRepository;
    private final CreditTransactionRepository creditTransactionRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;


    // Apply for a job
    public JobApplicationResponseDto applyForJob(
            Long jobId,
            Long providerUserId,
            JobApplicationRequestDto request) {

        // Lock the job before checking its status.
        Job job = jobRepository.findByIdForUpdate(jobId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Job not found."));

        if (job.getStatus() != JobStatus.ACTIVE) {
            throw new IllegalStateException(
                    "You cannot apply for a job that is not active.");
        }

        User providerUser = userRepository.findById(providerUserId)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found."));

        // Lock the provider profile before checking and deducting credits.
        ProviderProfile providerProfile =
                providerProfileRepository.findByUserForUpdate(providerUser)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Complete your provider profile first."));

        if (providerProfile.getProviderStatus() != ProviderStatus.ACTIVE) {
            throw new IllegalStateException(
                    "Your provider profile must be active to apply.");
        }

        if (job.getCustomer().getId().equals(providerUserId)) {
            throw new IllegalStateException(
                    "You cannot apply for your own job.");
        }

        if (jobApplicationRepository.existsByJobAndProviderProfile(
                job, providerProfile)) {
            throw new IllegalStateException(
                    "You have already applied for this job.");
        }

        // Checked under the provider row lock above.
        if (providerProfile.hasNegativeBalance()) {
            throw new IllegalStateException(
                    "Your credit balance is " + providerProfile.getCreditsBalance()
                            + " after a completed refund. Buy credits to restore it before applying.");
        }

        if (providerProfile.getCreditsBalance() < APPLICATION_CREDIT_COST) {
            throw new IllegalStateException(
                    "Insufficient credits to apply for this job.");
        }

        // Deduct one credit.
        providerProfile.deductCredits(APPLICATION_CREDIT_COST);

        // Create the application first so the ledger entry can be linked to it.
        JobApplication savedApplication = jobApplicationRepository.save(
                JobApplication.create(
                        job,
                        providerProfile,
                        request.message(),
                        APPLICATION_CREDIT_COST
                )
        );

        CreditTransaction transaction = CreditTransaction.createForApplication(
                providerProfile,
                savedApplication,
                TransactionType.JOB_APPLICATION,
                -APPLICATION_CREDIT_COST,
                providerProfile.getCreditsBalance(),
                "Credit spent applying for job #" + jobId
        );

        creditTransactionRepository.save(transaction);

        notificationService.createNotification(
                job.getCustomer().getId(),
                NotificationMessages.applicationReceived(savedApplication)
        );

        return JobApplicationMapper.toResponseDto(savedApplication);
    }


    // Get all applications for a job owned by the customer
    @Transactional(readOnly = true)
    public List<JobApplicationResponseDto> getApplicationsByJob(
            Long jobId,
            Long customerId) {

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Job not found."));

        if (!job.getCustomer().getId().equals(customerId)) {
            throw new IllegalArgumentException(
                    "You are not authorized to view applications for this job.");
        }

        return jobApplicationRepository.findByJob(job)
                .stream()
                .map(JobApplicationMapper::toResponseDto)
                .toList();
    }


    // Get all applications submitted by a provider
    @Transactional(readOnly = true)
    public List<JobApplicationResponseDto> getApplicationsByProvider(
            Long providerUserId) {

        User user = userRepository.findById(providerUserId)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found."));

        ProviderProfile profile = providerProfileRepository.findByUser(user)
                .orElseThrow(() ->
                        new IllegalArgumentException("Provider profile not found."));

        return jobApplicationRepository.findByProviderProfile(profile)
                .stream()
                .map(JobApplicationMapper::toResponseDto)
                .toList();
    }


    // Accept an application
    public JobApplicationResponseDto acceptApplication(
            Long customerId,
            Long applicationId) {

        JobApplication application = findApplication(applicationId);

        // Lock the job before checking accepted applications.
        Long jobId = application.getJob().getId();

        Job job = jobRepository.findByIdForUpdate(jobId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Job not found."));

        verifyJobOwnership(job, customerId);

        if (job.getStatus() != JobStatus.ACTIVE) {
            throw new IllegalStateException("This job is not active.");
        }

        if (jobApplicationRepository.countByJobAndStatus(
                job, ApplicationStatus.ACCEPTED) > 0) {
            throw new IllegalStateException(
                    "This job already has an accepted provider.");
        }

        application.accept();

        job.markAsFilled();

        // Close all other pending applications.
        List<JobApplication> otherApplications =
                jobApplicationRepository.findByJobAndStatus(
                        job, ApplicationStatus.PENDING);

        otherApplications.stream()
                .filter(other -> !other.getId().equals(applicationId))
                .forEach(JobApplication::close);

        jobRepository.save(job);

        notificationService.createNotification(
                application.getProviderProfile().getUser().getId(),
                NotificationMessages.applicationAccepted(application)
        );

        return JobApplicationMapper.toResponseDto(
                jobApplicationRepository.save(application)
        );
    }


    // Reject an application
    public JobApplicationResponseDto rejectApplication(
            Long customerId,
            Long applicationId) {

        JobApplication application = findApplication(applicationId);

        verifyJobOwnership(application.getJob(), customerId);

        application.reject();

        notificationService.createNotification(
                application.getProviderProfile().getUser().getId(),
                NotificationMessages.applicationRejected(application)
        );

        return JobApplicationMapper.toResponseDto(
                jobApplicationRepository.save(application)
        );
    }


    // Withdraw an application
    public JobApplicationResponseDto withdrawApplication(
            Long providerUserId,
            Long applicationId) {

        JobApplication application = findApplication(applicationId);

        if (!application.getProviderProfile().getUser().getId()
                .equals(providerUserId)) {
            throw new IllegalArgumentException(
                    "You cannot withdraw another provider's application.");
        }

        application.withdraw();

        return JobApplicationMapper.toResponseDto(
                jobApplicationRepository.save(application)
        );
    }


    // Find an application by ID
    private JobApplication findApplication(Long applicationId) {

        return jobApplicationRepository.findById(applicationId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Application not found."));
    }


    // Verify job ownership
    private void verifyJobOwnership(Job job, Long customerId) {

        if (!job.getCustomer().getId().equals(customerId)) {
            throw new IllegalArgumentException(
                    "You are not authorized to manage applications for this job.");
        }
    }
}
