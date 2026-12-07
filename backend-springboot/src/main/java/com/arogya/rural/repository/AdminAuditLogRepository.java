package com.arogya.rural.repository;
import com.arogya.rural.entity.AdminAuditLog;
import org.springframework.data.jpa.repository.*;
public interface AdminAuditLogRepository extends JpaRepository<AdminAuditLog,Long>, JpaSpecificationExecutor<AdminAuditLog> {  }
