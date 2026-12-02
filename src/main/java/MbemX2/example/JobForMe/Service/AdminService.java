
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Admin.CreditAdjustmentRequestDto;
import MbemX2.example.JobForMe.Dto.User.UserSuspensionRequestDto;
import MbemX2.example.JobForMe.Dto.User.UserSuspensionResponseDto;

import MbemX2.example.JobForMe.Dto.Credit.CreditPackageResponseDto;
import MbemX2.example.JobForMe.Dto.Credit.CreditTransactionResponseDto;
import MbemX2.example.JobForMe.Dto.CreditDto.CreditPackageRequestDto;
import MbemX2.example.JobForMe.Dto.Job.JobResponseDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentResponseDto;
import MbemX2.example.JobForMe.Dto.Provider.ProviderProfileResponseDto;
import MbemX2.example.JobForMe.Dto.Refund.RefundResponseDto;
import MbemX2.example.JobForMe.Dto.User.UserResponseDto;

import MbemX2.example.JobForMe.Entity.AdminAuditLog;
import MbemX2.example.JobForMe.Entity.CreditTransaction;
import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.RefundRequest;
import MbemX2.example.JobForMe.Entity.User;

import MbemX2.example.JobForMe.Mapper.CreditTransactionMapper;
import MbemX2.example.JobForMe.Mapper.JobMapper;
import MbemX2.example.JobForMe.Mapper.PaymentMapper;
import MbemX2.example.JobForMe.Mapper.ProviderProfileMapper;
import MbemX2.example.JobForMe.Mapper.RefundRequestMapper;
import MbemX2.example.JobForMe.Mapper.UserMapper;

import MbemX2.example.JobForMe.Repository.AdminAuditLogRepository;
import MbemX2.example.JobForMe.Repository.CreditTransactionRepository;
import MbemX2.example.JobForMe.Repository.JobRepository;
import MbemX2.example.JobForMe.Repository.PaymentRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.RefundRequestRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;

import MbemX2.example.JobForMe.enums.JobStatus;
import MbemX2.example.JobForMe.enums.PaymentStatus;
import MbemX2.example.JobForMe.enums.ProviderStatus;
import MbemX2.example.JobForMe.enums.RefundStatus;
import MbemX2.example.JobForMe.enums.RoleName;
import MbemX2.example.JobForMe.enums.TransactionType;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class AdminService {

    private final UserRepository userRepository;
    private final UserSuspensionService userSuspensionService;
    private final PaymentRepository paymentRepository;
    private final CreditPackageService creditPackageService;
    private final JobRepository jobRepository;
    private final RefundRequestRepository refundRequestRepository;
    private final ProviderProfileRepository providerProfileRepository;
    private final CreditTransactionRepository creditTransactionRepository;
    private final AdminAuditLogRepository adminAuditLogRepository;
    private final RefundService refundService;
    private final JobService jobService;
    private final ApplicationRefundService applicationRefundService;

    /**
     * Adds or deducts credits from a provider's balance.
     */
    public CreditTransactionResponseDto adjustProviderCredits(
            Long adminId,
            Long providerProfileId,
            CreditAdjustmentRequestDto request,
            String ipAddress) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        // Provider row lock shared with job applications, payment confirmations and refund
        // completions, so concurrent balance changes cannot overwrite each other.
        ProviderProfile providerProfile =
                providerProfileRepository.findByIdForUpdate(providerProfileId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Provider profile not found."
                        ));

        if (request.amount() == null || request.amount() <= 0) {
            throw new IllegalArgumentException(
                    "Credit adjustment amount must be greater than zero."
            );
        }

        if (request.addCredits() == null) {
            throw new IllegalArgumentException(
                    "Specify whether credits should be added or deducted."
            );
        }

        int amount = request.amount();

        if (request.addCredits()) {
            providerProfile.addCredits(amount);
        } else {
            providerProfile.deductCredits(amount);
            amount = -amount;
        }

        providerProfileRepository.save(providerProfile);

        CreditTransaction transaction = CreditTransaction.create(
                providerProfile,
                TransactionType.ADMIN_ADJUSTMENT,
                amount,
                providerProfile.getCreditsBalance(),
                request.reason()
        );

        CreditTransaction savedTransaction =
                creditTransactionRepository.save(transaction);

        AdminAuditLog auditLog = AdminAuditLog.create(
                admin,
                "ADJUST_PROVIDER_CREDITS",
                "PROVIDER_PROFILE",
                providerProfileId,
                "Administrator adjusted provider credits by "
                        + amount + ". Reason: " + request.reason(),
                ipAddress
        );

        adminAuditLogRepository.save(auditLog);

        return CreditTransactionMapper.toResponseDto(savedTransaction);
    }

    private User findUser(Long userId) {

        return userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "User not found."
                ));
    }

    private void validateAdministrator(User admin) {

        if (!admin.getRoles().contains(RoleName.ADMIN)) {
            throw new SecurityException(
                    "Only administrators can perform this operation."
            );
        }
    }

    /**
     * Reviews a refund request (PATCH /api/admin/refunds/{id}/review).
     *
     * <p>The request checks of this route are kept as they were (unknown administrator or refund
     * request and a missing or unsupported decision are 400). The decision itself, its audit entry
     * and the notification are made by RefundService, exactly as for /api/refunds/{id}/approve and
     * /reject. Only the existence of the refund request is checked here, so the first time it is
     * actually read is under RefundService's row lock.</p>
     */
    public RefundResponseDto reviewRefundRequest(
            Long adminId,
            Long refundRequestId,
            RefundStatus decision,
            String adminResponse,
            String ipAddress) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        if (!refundRequestRepository.existsById(refundRequestId)) {
            throw new IllegalArgumentException(
                    "Refund request not found."
            );
        }

        if (decision == null) {
            throw new IllegalArgumentException(
                    "Refund decision is required."
            );
        }

        if (decision == RefundStatus.APPROVED) {
            return refundService.approveRefund(adminId, refundRequestId, adminResponse, ipAddress);
        }

        if (decision == RefundStatus.REJECTED) {
            return refundService.rejectRefund(adminId, refundRequestId, adminResponse, ipAddress);
        }

        throw new IllegalArgumentException(
                "Administrator can only approve or reject refund requests."
        );
    }

    /**
     * Suspends an active job.
     */
    public JobResponseDto suspendJob(
            Long adminId,
            Long jobId,
            String reason,
            String ipAddress) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException(
                    "A reason for suspending the job is required."
            );
        }

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Job not found."
                ));

        job.suspend();

        Job savedJob = jobRepository.save(job);

        AdminAuditLog auditLog = AdminAuditLog.create(
                admin,
                "SUSPEND_JOB",
                "JOB",
                jobId,
                "Job suspended. Reason: " + reason.trim(),
                ipAddress
        );

        adminAuditLogRepository.save(auditLog);

        return JobMapper.toResponseDto(savedJob);
    }

    /**
     * Removes a job (soft delete) and gives back the credits of its pending applications
     * (rule RG-C11). Refused (409) when a provider has already been accepted for the job.
     */
    public JobResponseDto deleteJob(
            Long adminId,
            Long jobId,
            String reason,
            String ipAddress) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException(
                    "A reason for deleting the job is required."
            );
        }

        // Lock the job so no application or acceptance can happen during the deletion.
        Job job = jobRepository.findByIdForUpdate(jobId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Job not found."
                ));

        jobService.ensureNoAcceptedApplication(job);

        job.delete();

        Job savedJob = jobRepository.save(job);

        int refunded = applicationRefundService.refundPendingApplications(savedJob);

        adminAuditLogRepository.save(AdminAuditLog.create(
                admin,
                "DELETE_JOB",
                "JOB",
                jobId,
                "Job deleted. Pending applications refunded: " + refunded + ". Reason: " + reason.trim(),
                ipAddress
        ));

        return JobMapper.toResponseDto(savedJob);
    }

    /**
     * Reactivates a suspended job.
     */
    public JobResponseDto reactivateJob(
            Long adminId,
            Long jobId,
            String ipAddress) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Job not found."
                ));

        job.reactivate();

        Job savedJob = jobRepository.save(job);

        AdminAuditLog auditLog = AdminAuditLog.create(
                admin,
                "REACTIVATE_JOB",
                "JOB",
                jobId,
                "Suspended job reactivated.",
                ipAddress
        );

        adminAuditLogRepository.save(auditLog);

        return JobMapper.toResponseDto(savedJob);
    }

    /**
     * Retrieves jobs with a specific status.
     */
    @Transactional(readOnly = true)
    public List<JobResponseDto> getJobsByStatus(
            Long adminId,
            JobStatus status) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        if (status == null) {
            throw new IllegalArgumentException(
                    "Job status is required."
            );
        }

        return jobRepository.findByStatus(status)
                .stream()
                .map(JobMapper::toResponseDto)
                .toList();
    }

    /**
     * Retrieves all registered users.
     */
    @Transactional(readOnly = true)
    public List<UserResponseDto> getAllUsers(Long adminId) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        return userRepository.findAll()
                .stream()
                .map(UserMapper::toResponseDto)
                .toList();
    }

    /**
     * Retrieves the details of a specific user.
     */
    @Transactional(readOnly = true)
    public UserResponseDto getUserDetails(
            Long adminId,
            Long userId) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        User user = findUser(userId);

        return UserMapper.toResponseDto(user);
    }

    /**
     * Retrieves all provider profiles.
     */
    @Transactional(readOnly = true)
    public List<ProviderProfileResponseDto> getAllProviderProfiles(
            Long adminId) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        return providerProfileRepository.findAll()
                .stream()
                .map(ProviderProfileMapper::toResponseDto)
                .toList();
    }

    /**
     * Retrieves one provider profile.
     */
    @Transactional(readOnly = true)
    public ProviderProfileResponseDto getProviderProfile(
            Long adminId,
            Long providerProfileId) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        ProviderProfile providerProfile =
                providerProfileRepository.findById(providerProfileId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Provider profile not found."
                        ));

        return ProviderProfileMapper.toResponseDto(providerProfile);
    }

    /**
     * Retrieves provider profiles by activation status.
     */
    @Transactional(readOnly = true)
    public List<ProviderProfileResponseDto> getProviderProfilesByStatus(
            Long adminId,
            ProviderStatus status) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        if (status == null) {
            throw new IllegalArgumentException(
                    "Provider status is required."
            );
        }

        return providerProfileRepository.findAll()
                .stream()
                .filter(profile -> profile.getProviderStatus() == status)
                .map(ProviderProfileMapper::toResponseDto)
                .toList();
    }

    /**
     * Creates a credit package.
     */
    public CreditPackageResponseDto createCreditPackage(
            Long adminId,
            CreditPackageRequestDto request,
            String ipAddress) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        CreditPackageResponseDto response =
                creditPackageService.createPackage(request);

        recordPackageAudit(
                admin,
                "CREATE_CREDIT_PACKAGE",
                response.id(),
                "Created credit package: " + response.name(),
                ipAddress
        );

        return response;
    }

    /**
     * Updates a credit package.
     */
    public CreditPackageResponseDto updateCreditPackage(
            Long adminId,
            Long packageId,
            CreditPackageRequestDto request,
            String ipAddress) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        CreditPackageResponseDto response =
                creditPackageService.updatePackage(packageId, request);

        recordPackageAudit(
                admin,
                "UPDATE_CREDIT_PACKAGE",
                packageId,
                "Updated credit package: " + response.name(),
                ipAddress
        );

        return response;
    }

    /**
     * Activates a credit package.
     */
    public CreditPackageResponseDto activateCreditPackage(
            Long adminId,
            Long packageId,
            String ipAddress) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        CreditPackageResponseDto response =
                creditPackageService.activatePackage(packageId);

        recordPackageAudit(
                admin,
                "ACTIVATE_CREDIT_PACKAGE",
                packageId,
                "Activated credit package.",
                ipAddress
        );

        return response;
    }

    /**
     * Deactivates a credit package.
     */
    public CreditPackageResponseDto deactivateCreditPackage(
            Long adminId,
            Long packageId,
            String ipAddress) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        CreditPackageResponseDto response =
                creditPackageService.deactivatePackage(packageId);

        recordPackageAudit(
                admin,
                "DEACTIVATE_CREDIT_PACKAGE",
                packageId,
                "Deactivated credit package.",
                ipAddress
        );

        return response;
    }

    /**
     * Records credit-package administration activity.
     */
    private void recordPackageAudit(
            User admin,
            String action,
            Long packageId,
            String description,
            String ipAddress) {

        AdminAuditLog auditLog = AdminAuditLog.create(
                admin,
                action,
                "CREDIT_PACKAGE",
                packageId,
                description,
                ipAddress
        );

        adminAuditLogRepository.save(auditLog);
    }

    /**
     * Retrieves all payments.
     */
    @Transactional(readOnly = true)
    public List<PaymentResponseDto> getAllPayments(Long adminId) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        return paymentRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(PaymentMapper::toResponseDto)
                .toList();
    }

    /**
     * Retrieves one payment by ID.
     */
    @Transactional(readOnly = true)
    public PaymentResponseDto getPaymentDetails(
            Long adminId,
            Long paymentId) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Payment not found."
                ));

        return PaymentMapper.toResponseDto(payment);
    }

    /**
     * Retrieves payments filtered by payment status.
     */
    @Transactional(readOnly = true)
    public List<PaymentResponseDto> getPaymentsByStatus(
            Long adminId,
            PaymentStatus status) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        if (status == null) {
            throw new IllegalArgumentException(
                    "Payment status is required."
            );
        }

        return paymentRepository.findByPaymentStatus(status)
                .stream()
                .map(PaymentMapper::toResponseDto)
                .toList();
    }

    /**
     * Retrieves all refund requests for administrator review.
     */
    @Transactional(readOnly = true)
    public List<RefundResponseDto> getAllRefundRequests(Long adminId) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        return refundRequestRepository.findAll()
                .stream()
                .map(RefundRequestMapper::toResponseDto)
                .toList();
    }

    /**
     * Retrieves refund requests filtered by status.
     */
    @Transactional(readOnly = true)
    public List<RefundResponseDto> getRefundRequestsByStatus(
            Long adminId,
            RefundStatus status) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        if (status == null) {
            throw new IllegalArgumentException(
                    "Refund status is required."
            );
        }

        return refundRequestRepository.findByRefundStatus(status)
                .stream()
                .map(RefundRequestMapper::toResponseDto)
                .toList();
    }

    /**
     * Retrieves one refund request by ID.
     */
    @Transactional(readOnly = true)
    public RefundResponseDto getRefundRequestDetails(
            Long adminId,
            Long refundRequestId) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        RefundRequest refundRequest = refundRequestRepository
                .findById(refundRequestId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Refund request not found."
                ));

        return RefundRequestMapper.toResponseDto(refundRequest);
    }

    /**
     * Suspends a user account through the suspension service.
     */
    public UserSuspensionResponseDto suspendUser(
            Long adminId,
            Long userId,
            UserSuspensionRequestDto request) {

        return userSuspensionService.suspendUser(
                adminId,
                userId,
                request
        );
    }

    /**
     * Reactivates a suspended user account.
     */
    public UserSuspensionResponseDto reactivateUser(
            Long adminId,
            Long userId) {

        return userSuspensionService.reactivateUser(
                adminId,
                userId
        );
    }

    /**
     * Retrieves all suspension records for a particular user.
     */
    @Transactional(readOnly = true)
    public List<UserSuspensionResponseDto> getUserSuspensionHistory(
            Long adminId,
            Long userId) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        return userSuspensionService.getSuspensionsByUser(userId);
    }

    /**
     * Retrieves all currently active user suspensions.
     */
    @Transactional(readOnly = true)
    public List<UserSuspensionResponseDto> getAllActiveSuspensions(
            Long adminId) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        return userSuspensionService.getActiveSuspensions();
    }

    /**
     * Suspends an active provider profile as an administrator.
     */
    public ProviderProfileResponseDto suspendProviderProfile(
            Long adminId,
            Long providerProfileId,
            String ipAddress) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        ProviderProfile profile = providerProfileRepository
                .findById(providerProfileId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Provider profile not found."
                ));

        profile.suspend();

        ProviderProfile savedProfile =
                providerProfileRepository.save(profile);

        AdminAuditLog auditLog = AdminAuditLog.create(
                admin,
                "SUSPEND_PROVIDER_PROFILE",
                "PROVIDER_PROFILE",
                providerProfileId,
                "Administrator suspended provider profile.",
                ipAddress
        );

        adminAuditLogRepository.save(auditLog);

        return ProviderProfileMapper.toResponseDto(savedProfile);
    }

    /**
     * Suspends an active provider profile without recording an audit log.
     */
    public ProviderProfileResponseDto suspendProviderProfile(
            Long adminId,
            Long providerProfileId) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        ProviderProfile profile = providerProfileRepository
                .findById(providerProfileId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Provider profile not found."
                ));

        profile.suspend();

        ProviderProfile savedProfile =
                providerProfileRepository.save(profile);

        return ProviderProfileMapper.toResponseDto(savedProfile);
    }
}
