package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Entity.CreditTransaction;
import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.JobApplication;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Repository.CreditTransactionRepository;
import MbemX2.example.JobForMe.Repository.JobApplicationRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.enums.ApplicationStatus;
import MbemX2.example.JobForMe.enums.TransactionType;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

/**
 * Gives providers back the credits they spent on applications to a job that was removed
 * (deleted by its customer or by an administrator). Rule RG-C11.
 *
 * <p>Each PENDING application is closed and its credits are returned with one REFUND ledger
 * entry linked to the application. A refund cannot happen twice: an application that is no
 * longer PENDING is skipped, and the database allows only one REFUND per application.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApplicationRefundService {

    private final JobApplicationRepository jobApplicationRepository;
    private final ProviderProfileRepository providerProfileRepository;
    private final CreditTransactionRepository creditTransactionRepository;
    private final NotificationService notificationService;

    /**
     * Must run in the caller's transaction, with the job row already locked, so that no new
     * application or acceptance can happen at the same time.
     *
     * @return the number of applications refunded
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public int refundPendingApplications(Job lockedJob) {

        // Lock order: job (by the caller), then providers in id order, as everywhere else.
        List<JobApplication> pending = jobApplicationRepository
                .findByJobAndStatus(lockedJob, ApplicationStatus.PENDING)
                .stream()
                .sorted(Comparator.comparing(application -> application.getProviderProfile().getId()))
                .toList();

        int refunded = 0;

        for (JobApplication application : pending) {

            application.close();
            jobApplicationRepository.save(application);

            int credits = application.getCreditsSpent() == null ? 0 : application.getCreditsSpent();

            if (credits <= 0) {
                continue;
            }

            ProviderProfile provider = providerProfileRepository
                    .findByIdForUpdate(application.getProviderProfile().getId())
                    .orElseThrow(() -> new IllegalStateException("Provider profile not found."));

            provider.addCredits(credits);

            creditTransactionRepository.save(CreditTransaction.createForApplication(
                    provider,
                    application,
                    TransactionType.REFUND,
                    credits,
                    provider.getCreditsBalance(),
                    NotificationMessages.refundLedgerDescription(lockedJob, credits)
            ));

            NotificationText text = NotificationMessages.applicationRefunded(lockedJob, credits);
            notificationService.createNotification(provider.getUser().getId(), text);

            refunded++;
        }

        log.info("Job #{} removed: {} pending application(s) refunded.", lockedJob.getId(), refunded);

        return refunded;
    }
}
