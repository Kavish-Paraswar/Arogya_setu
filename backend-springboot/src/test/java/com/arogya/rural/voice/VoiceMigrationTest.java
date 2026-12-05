package com.arogya.rural.voice;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.core.io.FileSystemResource;
import java.sql.*;
import static org.assertj.core.api.Assertions.*;

/** Dedicated scratch schema only; this never reads application credentials or uses port 3306. */
@EnabledIfEnvironmentVariable(named="VOICE_TEST_MYSQL_URL",matches="jdbc:mysql://127\\.0\\.0\\.1:13307/voice_agent_test\\?serverTimezone=UTC")
class VoiceMigrationTest {
    @Test void additiveMigrationPreservesExistingRowsAndCreatesDisabledControl() throws Exception {
        try(var c=DriverManager.getConnection("jdbc:mysql://127.0.0.1:13307/voice_agent_migration_test?serverTimezone=UTC","root","");var s=c.createStatement()) {
            // Explicit isolated-schema cleanup permits repeatable verification.
            for(String table:new String[]{"voice_self_service_calls","voice_proposals","voice_conversations","voice_turns","voice_callbacks","voice_attempts","voice_jobs","voice_followups","voice_preferences","voice_audit","voice_suppressions","voice_control"}) s.execute("DROP TABLE IF EXISTS "+table);
            s.execute("DROP TABLE IF EXISTS notifications");
            for(String table:new String[]{"users","patients","doctors","appointments","doctor_availability","notifications"}) {
                s.execute("CREATE TABLE IF NOT EXISTS "+table+" (id BIGINT PRIMARY KEY, sentinel VARCHAR(30)) ENGINE=InnoDB");
                s.execute("INSERT IGNORE INTO "+table+" VALUES (1,'preserve-me')");
            }
            ScriptUtils.executeSqlScript(c,new FileSystemResource("migrations/003_voice_communication.sql"));
            ScriptUtils.executeSqlScript(c,new FileSystemResource("migrations/004_voice_conversations.sql"));
            ScriptUtils.executeSqlScript(c,new FileSystemResource("migrations/005_voice_notification_dedup.sql"));
            ScriptUtils.executeSqlScript(c,new FileSystemResource("migrations/006_voice_response_metrics.sql"));
            ScriptUtils.executeSqlScript(c,new FileSystemResource("migrations/007_voice_self_service.sql"));
            try(var r=s.executeQuery("SELECT COUNT(*) FROM voice_self_service_calls")) {assertThat(r.next()).isTrue();assertThat(r.getLong(1)).isZero();}
            try(var r=s.executeQuery("SELECT sentinel,delivery_key FROM notifications WHERE id=1")) {assertThat(r.next()).isTrue();assertThat(r.getString(1)).isEqualTo("preserve-me");assertThat(r.getString(2)).isNull();}
            for(String table:new String[]{"users","patients","doctors","appointments"}) {
                try(var r=s.executeQuery("SELECT sentinel FROM "+table+" WHERE id=1")) {assertThat(r.next()).isTrue();assertThat(r.getString(1)).isEqualTo("preserve-me");}
            }
            try(var r=s.executeQuery("SELECT enabled,reserved_today FROM voice_control WHERE id=1")) {assertThat(r.next()).isTrue();assertThat(r.getBoolean(1)).isFalse();assertThat(r.getInt(2)).isZero();}
            s.execute("INSERT INTO voice_jobs (patient_id,doctor_id,deduplication_key,attempt_count,max_attempts,version) VALUES (1,1,'duplicate-test',0,3,0)");
            assertThatThrownBy(()->s.execute("INSERT INTO voice_jobs (patient_id,doctor_id,deduplication_key,attempt_count,max_attempts,version) VALUES (1,1,'duplicate-test',0,3,0)")).isInstanceOf(SQLException.class);
            assertThatThrownBy(()->s.execute("INSERT INTO voice_jobs (patient_id,doctor_id,deduplication_key,attempt_count,max_attempts,version) VALUES (999,1,'foreign-key-test',0,3,0)")).isInstanceOf(SQLException.class);
        }
    }
}
