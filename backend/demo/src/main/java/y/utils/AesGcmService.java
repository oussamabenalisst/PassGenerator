package y.utils;

import io.github.cdimascio.dotenv.Dotenv;

import javax.crypto.Cipher;
import javax.crypto.AEADBadTagException;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

public final class AesGcmService {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String VERSION = "v1";
    private static final int KEY_LENGTH_BYTES = 32;
    private static final int IV_LENGTH_BYTES = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private static final int TAG_LENGTH_BYTES = TAG_LENGTH_BITS / 8;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final SecretKey masterKey;

    public AesGcmService(SecretKey masterKey) {
        if (masterKey == null || !"AES".equalsIgnoreCase(masterKey.getAlgorithm())) {
            throw new IllegalArgumentException("The master key must be a valid AES key.");
        }

        byte[] encodedKey = masterKey.getEncoded();
        if (encodedKey == null) {
            throw new IllegalArgumentException("The master key must expose its encoded key bytes.");
        }
        if (encodedKey.length != KEY_LENGTH_BYTES) {
            throw new IllegalArgumentException("The AES master key must be exactly 32 bytes (256 bits).");
        }

        byte[] keyCopy = encodedKey.clone();
        try {
            this.masterKey = new SecretKeySpec(keyCopy, "AES");
        } finally {
            Arrays.fill(keyCopy, (byte) 0);
        }
    }

    public static SecretKey loadMasterKeyFromEnvironment() {
        String configuredKey = System.getenv("Key");
        if (configuredKey == null || configuredKey.isBlank()) {
            configuredKey = Dotenv.configure().ignoreIfMissing().load().get("Key");
        }
        if (configuredKey == null || configuredKey.isBlank()) {
            throw new IllegalStateException("Key is not set in the environment or backend/demo/.env.");
        }

        try {
            try {
                byte[] decoded = Base64.getDecoder().decode(configuredKey);
                if (decoded.length == KEY_LENGTH_BYTES) {
                    return new SecretKeySpec(decoded, "AES");
                }
            } catch (IllegalArgumentException ignored) {
                // Not valid Base64; fall back to passphrase derivation.
            }

            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] keyBytes = digest.digest(configuredKey.getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(keyBytes, "AES");
        } catch (Exception e) {
            throw new IllegalStateException("Unable to initialize AES master key.", e);
        }
    }

    public static AesGcmService fromEnvironment() {
        return new AesGcmService(loadMasterKeyFromEnvironment());
    }

    public String encrypt(String plainText) {
        if (plainText == null) {
            throw new IllegalArgumentException("Plaintext must not be null.");
        }

        byte[] iv = new byte[IV_LENGTH_BYTES];
        SECURE_RANDOM.nextBytes(iv);

        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, masterKey, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] ciphertextWithTag = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            return VERSION + ":" + Base64.getEncoder().encodeToString(iv) + ":"
                    + Base64.getEncoder().encodeToString(ciphertextWithTag);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Unable to encrypt plaintext with AES-256-GCM.", e);
        }
    }

    public String decrypt(String encryptedPayload) {
        if (encryptedPayload == null) {
            throw new IllegalArgumentException("Encrypted payload must not be null.");
        }

        String[] parts = encryptedPayload.split(":", -1);
        if (parts.length != 3 || !VERSION.equals(parts[0])) {
            throw new IllegalArgumentException(
                    "Encrypted payload must use the format v1:<base64_iv>:<base64_ciphertext>.");
        }

        byte[] iv;
        byte[] ciphertextWithTag;
        try {
            iv = Base64.getDecoder().decode(parts[1]);
            ciphertextWithTag = Base64.getDecoder().decode(parts[2]);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Encrypted payload contains invalid Base64 data.", e);
        }

        if (iv.length != IV_LENGTH_BYTES) {
            throw new IllegalArgumentException("Encrypted payload IV must be exactly 12 bytes.");
        }
        if (ciphertextWithTag.length < TAG_LENGTH_BYTES) {
            throw new IllegalArgumentException("Encrypted payload is too short to contain a GCM authentication tag.");
        }

        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, masterKey, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            return new String(cipher.doFinal(ciphertextWithTag), StandardCharsets.UTF_8);
        } catch (AEADBadTagException e) {
            throw new IllegalArgumentException(
                    "AES-GCM authentication failed; the payload was tampered with or the key is incorrect.", e);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Unable to decrypt payload with AES-256-GCM.", e);
        }
    }
}
