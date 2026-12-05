package com.arogya.rural.voice;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface VoiceProposalRepository extends JpaRepository<VoiceProposal,String> {
    List<VoiceProposal> findByPatientIdAndState(Long patientId,String state);
    List<VoiceProposal> findByConversationIdAndState(String conversationId,String state);
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("delete from VoiceProposal p where p.conversationId in :ids")
    void deleteForConversations(java.util.List<String> ids);
}
