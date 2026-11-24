
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Admin.AdminAuditLogResponseDto;
import MbemX2.example.JobForMe.Entity.AdminAuditLog;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Mapper.AdminAuditLogMapper;
import MbemX2.example.JobForMe.Repository.AdminAuditLogRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.RoleName;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class AdminAuditLogService {

    private final AdminAuditLogRepository adminAuditLogRepository;
    private final UserRepository userRepository;

    /**
     * Records an administrator action.
     */
    public AdminAuditLogResponseDto recordAction(
            Long adminId,
            String action,
            String targetType,
            Long targetId,
            String description,
            String ipAddress) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        AdminAuditLog auditLog = AdminAuditLog.create(
                admin,
                action,
                targetType,
                targetId,
                description,
                ipAddress
        );

        AdminAuditLog savedLog =
                adminAuditLogRepository.save(auditLog);

        return AdminAuditLogMapper.toResponseDto(savedLog);
    }

    /**
     * Retrieves an audit log by its ID.
     */
    @Transactional(readOnly = true)
    public AdminAuditLogResponseDto getAuditLogById(Long auditLogId) {

        AdminAuditLog auditLog =
                adminAuditLogRepository.findById(auditLogId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Audit log not found."
                        ));

        return AdminAuditLogMapper.toResponseDto(auditLog);
    }

    /**
     * Retrieves all actions performed by a particular administrator.
     */
    @Transactional(readOnly = true)
    public List<AdminAuditLogResponseDto> getLogsByAdmin(Long adminId) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        return adminAuditLogRepository
                .findByAdminOrderByCreatedAtDesc(admin)
                .stream()
                .map(AdminAuditLogMapper::toResponseDto)
                .toList();
    }

    /**
     * Retrieves all administrator audit logs.
     */
    @Transactional(readOnly = true)
    public List<AdminAuditLogResponseDto> getAllAuditLogs() {

        return adminAuditLogRepository
                .findAllByOrderByCreatedAtDesc()
                .stream()
                .map(AdminAuditLogMapper::toResponseDto)
                .toList();
    }

    /**
     * Retrieves all audit logs after verifying the requesting administrator.
     */
    @Transactional(readOnly = true)
    public List<AdminAuditLogResponseDto> getAllAuditLogs(Long adminId) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        return adminAuditLogRepository
                .findAllByOrderByCreatedAtDesc()
                .stream()
                .map(AdminAuditLogMapper::toResponseDto)
                .toList();
    }

    /**
     * Retrieves audit logs created by a particular administrator.
     */
    @Transactional(readOnly = true)
    public List<AdminAuditLogResponseDto> getAuditLogsByAdmin(
            Long adminId,
            Long targetAdminId) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        User targetAdmin = findUser(targetAdminId);
        validateAdministrator(targetAdmin);

        return adminAuditLogRepository
                .findByAdminOrderByCreatedAtDesc(targetAdmin)
                .stream()
                .map(AdminAuditLogMapper::toResponseDto)
                .toList();
    }

    /**
     * Retrieves one audit log after verifying the requesting administrator.
     */
    @Transactional(readOnly = true)
    public AdminAuditLogResponseDto getAuditLogDetails(
            Long adminId,
            Long auditLogId) {

        User admin = findUser(adminId);
        validateAdministrator(admin);

        return getAuditLogById(auditLogId);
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
}
