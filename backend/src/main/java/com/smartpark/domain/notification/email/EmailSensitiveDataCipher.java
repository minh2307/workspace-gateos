package com.smartpark.domain.notification.email;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

@Component
@RequiredArgsConstructor
public class EmailSensitiveDataCipher {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final EmailNotificationProperties properties;

    @PostConstruct
    void validate() {
        if (!properties.isEnabled()) return;
        if (properties.getPayloadEncryptionKey() == null || properties.getPayloadEncryptionKey().isBlank()) {
            throw new IllegalStateException("MAIL_PAYLOAD_ENCRYPTION_KEY is required when email notifications are enabled");
        }
        if (properties.getPayloadEncryptionKey().length() < 32) {
            throw new IllegalStateException("MAIL_PAYLOAD_ENCRYPTION_KEY must be at least 32 characters");
        }
    }

    public String encrypt(String plaintext) {
        try {
            byte[] iv = new byte[12];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(128, iv));
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
            return "v1." + Base64.getUrlEncoder().withoutPadding().encodeToString(combined);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not protect mail payload", exception);
        }
    }

    public String decrypt(String ciphertext) {
        try {
            if (ciphertext == null || !ciphertext.startsWith("v1.")) throw new IllegalArgumentException("Unsupported protected payload");
            byte[] combined = Base64.getUrlDecoder().decode(ciphertext.substring(3));
            byte[] iv = java.util.Arrays.copyOfRange(combined, 0, 12);
            byte[] encrypted = java.util.Arrays.copyOfRange(combined, 12, combined.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception exception) {
            throw new EmailDeliveryException("EMAIL_PAYLOAD_DECRYPT_FAILED", false, "Protected email payload could not be decrypted", exception);
        }
    }

    private SecretKeySpec key() throws Exception {
        return new SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(secret().getBytes(StandardCharsets.UTF_8)), "AES");
    }

    private String secret() {
        String secret = properties.getPayloadEncryptionKey();
        if (secret == null || secret.isBlank() || secret.length() < 32) {
            throw new IllegalStateException("MAIL_PAYLOAD_ENCRYPTION_KEY is not configured safely");
        }
        return secret;
    }
}
