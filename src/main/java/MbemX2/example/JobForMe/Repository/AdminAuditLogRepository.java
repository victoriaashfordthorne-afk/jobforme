package MbemX2.example.JobForMe.Repository;

import MbemX2.example.JobForMe.Entity.AdminAuditLog;
import MbemX2.example.JobForMe.Entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AdminAuditLogRepository
        extends JpaRepository<AdminAuditLog, Long> {

    List<AdminAuditLog> findByAdminOrderByCreatedAtDesc(User admin);

    List<AdminAuditLog> findAllByOrderByCreatedAtDesc();
}