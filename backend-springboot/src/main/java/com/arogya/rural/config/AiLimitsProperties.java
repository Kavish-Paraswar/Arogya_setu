package com.arogya.rural.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Deployment-tunable limits for the AI features. Defaults equal the AI service's own defaults
 * (RAG_MAX_DOCUMENTS, RAG_MAX_DOCUMENT_CHARS, VOICE_MAX_AUDIO_BYTES, OCR_MAX_IMAGE_BYTES): keep both sides equal.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "ai")
public class AiLimitsProperties {

    private Rag rag = new Rag();
    private Voice voice = new Voice();
    private Ocr ocr = new Ocr();
    private Warmup warmup = new Warmup();

    @Getter
    @Setter
    public static class Rag {
        /** Most recent documents sent for record Q&A and summaries; older ones are left out. */
        private int maxDocuments = 200;
        /** Longer document text is cut and marked "[truncated]". */
        private int maxDocumentChars = 6000;
    }

    @Getter
    @Setter
    public static class Voice {
        private long maxAudioBytes = 15L * 1024L * 1024L;
    }

    @Getter
    @Setter
    public static class Ocr {
        private long maxImageBytes = 5L * 1024L * 1024L;
    }

    @Getter
    @Setter
    public static class Warmup {
        /** Wake the AI service when a user opens an AI screen (free-plan services sleep when idle). */
        private boolean enabled = true;
        /** At most one wake-up ping per this many seconds, across all users. */
        private int minIntervalSeconds = 60;
    }

    /** "15 MB", "512 KB": for limit messages. */
    public static String formatBytes(long bytes) {
        if (bytes >= 1024L * 1024L) {
            double megabytes = bytes / (1024.0 * 1024.0);
            return (megabytes == Math.rint(megabytes) ? String.valueOf((long) megabytes) : String.valueOf(megabytes)) + " MB";
        }
        return (bytes / 1024L) + " KB";
    }
}
