package com.arogya.rural.voice;
import org.springframework.data.jpa.repository.*;
public interface FollowUpTaskRepository extends JpaRepository<FollowUpTask, Long>, JpaSpecificationExecutor<FollowUpTask> {
    java.util.Optional<FollowUpTask> findByApprovalKey(String approvalKey);
    java.util.List<FollowUpTask> findByPatientIdOrderByDueAtDesc(Long patientId);
}

