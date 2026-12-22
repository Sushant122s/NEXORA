package com.acf.standalone.core;

import com.acf.standalone.ai.AiChatEngine;
import com.acf.standalone.auth.AuthRepository;
import com.acf.standalone.auth.SessionManager;
import com.acf.standalone.cloud.CloudGenEngine;
import com.acf.standalone.creator.CreatorToolkit;
import com.acf.standalone.security.KeyVault;
import com.acf.standalone.voice.VoiceStudioEngine;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

public final class NexoraSelfTestRunner {
    private NexoraSelfTestRunner() {}

    public static String runAllVerificationTests(KeyVault prodVault, SessionManager session,
                                                 AiChatEngine chatEngine, VoiceStudioEngine voiceEngine) {
        return runAllVerificationTests(null, prodVault, session, chatEngine, voiceEngine);
    }

    public static String runAllVerificationTests(android.content.Context ctx, KeyVault prodVault, SessionManager session,
                                                 AiChatEngine chatEngine, VoiceStudioEngine voiceEngine) {
        KeyVault isolatedTestVault = (ctx != null)
                ? new KeyVault(ctx.getSharedPreferences("nexora_v8_selftest_prefs", android.content.Context.MODE_PRIVATE), "nexora_v8_selftest_aes_gcm")
                : null;
        int passed = 0;
        int failed = 0;
        StringBuilder report = new StringBuilder();

        // T1: Password Strength Policy
        if (!AuthRepository.isValidStrongPassword("12345")
                && !AuthRepository.isValidStrongPassword("abcdef")
                && AuthRepository.isValidStrongPassword("Nexora@2026")) {
            passed++;
            report.append("[PASS] T1: Strong Password Validation\n");
        } else {
            failed++;
            report.append("[FAIL] T1: Strong Password Validation\n");
        }

        // T2: SafeLog Secret Redaction
        String redacted = SafeLog.redact("Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.abc Key sk-1234567890abcdef AIzaSyDummyKey12345");
        if (!redacted.contains("eyJhbGci") && !redacted.contains("sk-12345") && !redacted.contains("AIzaSyDummy")) {
            passed++;
            report.append("[PASS] T2: Log Secret Redaction\n");
        } else {
            failed++;
            report.append("[FAIL] T2: Log Secret Redaction\n");
        }

        // T3: AES-256-GCM Per-User Key Isolation (Isolated Test Vault Only)
        if (isolatedTestVault == null) {
            failed++;
            report.append("[FAIL] T3: Isolated test context unavailable\n");
        } else {
            try {
                isolatedTestVault.saveSecret("test_user_A", "slot1", "SECRET_ALPHA");
                String readA = isolatedTestVault.readSecret("test_user_A", "slot1");
                String readB = isolatedTestVault.readSecret("test_user_B", "slot1");
                isolatedTestVault.removeSecret("test_user_A", "slot1");
                if ("SECRET_ALPHA".equals(readA) && (readB == null || readB.isEmpty())) {
                    passed++;
                    report.append("[PASS] T3: AES-256-GCM Per-User Key Isolation (Isolated)\n");
                } else {
                    failed++;
                    report.append("[FAIL] T3: AES-256-GCM Per-User Key Isolation\n");
                }
            } catch (Exception e) {
                failed++;
                report.append("[FAIL] T3: KeyVault Exception: ").append(e.getMessage()).append("\n");
            }
        }

        // T4: SHA-256 Chat Cache Key Uniqueness
        List<AiChatEngine.ChatMessage> h1 = new ArrayList<>();
        h1.add(new AiChatEngine.ChatMessage("1", "user", "Hello", 1000L, false, ""));
        List<AiChatEngine.ChatMessage> h2 = new ArrayList<>();
        h2.add(new AiChatEngine.ChatMessage("2", "user", "Hello!", 1000L, false, ""));
        String k1 = chatEngine.computeCacheKey("u1", 0, "gemini-3.5-flash-lite", "sys", h1);
        String k2 = chatEngine.computeCacheKey("u1", 0, "gemini-3.5-flash-lite", "sys", h2);
        if (!k1.isEmpty() && !k1.equals(k2)) {
            passed++;
            report.append("[PASS] T4: SHA-256 Chat Cache Key Uniqueness\n");
        } else {
            failed++;
            report.append("[FAIL] T4: SHA-256 Chat Cache Key Uniqueness\n");
        }

        // T5: Voice Pronunciation & Chunking
        List<String> chunks = voiceEngine.chunkLongText(
                "NEXORA AI 4K studio mein aapka swagat hai. Yeh ek lamba paragraph hai jo automatic chunking ko test karta hai.",
                60
        );
        if (chunks.size() >= 2 && chunks.get(0).contains("Nex-ora")) {
            passed++;
            report.append("[PASS] T5: Voice Pronunciation & Chunking (").append(chunks.size()).append(" chunks)\n");
        } else {
            failed++;
            report.append("[FAIL] T5: Voice Pronunciation & Chunking\n");
        }

        // T6: Creator Toolkit Script & Hook Generator
        String pack = CreatorToolkit.generateCreatorPack("AI Video Editing", "YouTube Shorts", "Educational", "Hindi / Hinglish");
        if (pack.contains("HOOK") && pack.contains("SCRIPT")) {
            passed++;
            report.append("[PASS] T6: Creator Toolkit Script & Hook Generator\n");
        } else {
            failed++;
            report.append("[FAIL] T6: Creator Toolkit Script & Hook Generator\n");
        }

        // T7: Per-User Storage Directory Isolation
        File userDir = session.getUserDirectory("exports");
        if (userDir.getAbsolutePath().contains(session.getUid().isEmpty() ? "unauthenticated" : session.getUid())) {
            passed++;
            report.append("[PASS] T7: Per-User Storage Directory Isolation\n");
        } else {
            failed++;
            report.append("[FAIL] T7: Per-User Storage Directory Isolation\n");
        }

        // T8: CloudGen Dynamic Aspect Ratio Mapping
        if ("landscape_16_9".equals(CloudGenEngine.mapAspectRatioToFalImageSize("16:9"))
                && "square_hd".equals(CloudGenEngine.mapAspectRatioToFalImageSize("1:1"))
                && "portrait_16_9".equals(CloudGenEngine.mapAspectRatioToFalImageSize("9:16"))) {
            passed++;
            report.append("[PASS] T8: CloudGen Dynamic Aspect Ratio Mapping\n");
        } else {
            failed++;
            report.append("[FAIL] T8: CloudGen Dynamic Aspect Ratio Mapping\n");
        }

        // T9: RIFF/WAVE Header Validation Guard
        try {
            File badWav = new File(session.getUserDirectory("imports"), "test_bad.wav");
            try (FileOutputStream fos = new FileOutputStream(badWav)) {
                fos.write(new byte[64]); // 64 zero bytes (not a valid RIFF WAV)
            }
            boolean rejected = !VoiceStudioEngine.isValidRiffWav(badWav);
            badWav.delete();
            if (rejected) {
                passed++;
                report.append("[PASS] T9: Strict RIFF/WAVE Header Validator\n");
            } else {
                failed++;
                report.append("[FAIL] T9: Strict RIFF/WAVE Header Validator\n");
            }
        } catch (Exception e) {
            failed++;
            report.append("[FAIL] T9: WAV Validator Error: ").append(e.getMessage()).append("\n");
        }

        // T10: LocalMediaProvider Safe Content URI Generation
        String uriStr = LocalMediaProvider.getUriForFile(new File(userDir, "sample.mp4")).toString();
        if (uriStr.startsWith("content://com.nexora.standalone.v6.mediaprovider/")) {
            passed++;
            report.append("[PASS] T10: Safe ContentProvider URI Generation\n");
        } else {
            failed++;
            report.append("[FAIL] T10: Safe ContentProvider URI Generation\n");
        }

        // T11: KeyVault Keystore Alias Reset & Re-encryption Recovery (Isolated Test Vault Only)
        if (isolatedTestVault == null) {
            failed++;
            report.append("[FAIL] T11: Isolated test context unavailable\n");
        } else {
            try {
                isolatedTestVault.saveSecret("test_recovery_u", "k1", "VAL_123");
                isolatedTestVault.resetInvalidatedKeystoreAlias();
                String afterReset = isolatedTestVault.readSecret("test_recovery_u", "k1");
                isolatedTestVault.saveSecret("test_recovery_u", "k1", "VAL_456");
                String reEncrypted = isolatedTestVault.readSecret("test_recovery_u", "k1");
                isolatedTestVault.removeSecret("test_recovery_u", "k1");
                if ((afterReset == null || afterReset.isEmpty()) && "VAL_456".equals(reEncrypted)) {
                    passed++;
                    report.append("[PASS] T11: KeyVault Invalidated-Key Recovery (Isolated)\n");
                } else {
                    failed++;
                    report.append("[FAIL] T11: KeyVault Invalidated-Key Recovery\n");
                }
            } catch (Exception e) {
                failed++;
                report.append("[FAIL] T11: Exception: ").append(e.getMessage()).append("\n");
            }
        }

        // T12: Chat History Encrypted at Rest (No Plaintext JSON in SharedPreferences)
        if (session.isLoggedIn()) {
            chatEngine.persistForCurrentUser();
            String plainPref = session.getUserPrefs().getString("ai_chat_threads_v8", "");
            if (plainPref.isEmpty()) {
                passed++;
                report.append("[PASS] T12: Encrypted Chat Storage at Rest\n");
            } else {
                failed++;
                report.append("[FAIL] T12: Plaintext chat JSON still present\n");
            }
        }

        return "NEXORA v8.1 FULL PRODUCTION TEST SUITE: " + passed + " PASSED / " + failed + " FAILED\n\n" + report;
    }
}
