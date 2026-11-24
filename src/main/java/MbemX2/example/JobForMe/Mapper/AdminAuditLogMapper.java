package MbemX2.example.JobForMe.Mapper;




import MbemX2.example.JobForMe.Dto.Admin.AdminAuditLogResponseDto;
import MbemX2.example.JobForMe.Entity.AdminAuditLog;

public class AdminAuditLogMapper {

    private AdminAuditLogMapper() {
    }

    public static AdminAuditLogResponseDto toResponseDto(
            AdminAuditLog auditLog) {

        if (auditLog == null) {
            return null;
        }

        return new AdminAuditLogResponseDto(
                auditLog.getId(),
                UserMapper.toSummaryDto(auditLog.getAdmin()),
                auditLog.getAction(),
                auditLog.getTargetType(),
                auditLog.getTargetId(),
                auditLog.getDescription(),
                auditLog.getIpAddress(),
                auditLog.getCreatedAt()
        );
    }
}
