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
        String encodedKey = System.getenv("Key");
        if (encodedKey == null || encodedKey.isBlank()) {
            encodedKey = Dotenv.configure().ignoreIfMissing().load().get("Key");
        }
        if (encodedKey == null || encodedKey.isBlank()) {
            throw new IllegalStateException("Key is not set in the environment or backend/demo/.env.");
        }

        try {
            byte[] keyBytes = Base64.getDecoder().decode(encodedKey);
            if (keyBytes.length != KEY_LENGTH_BYTES) {
                Arrays.fill(keyBytes, (byte) 0);
                throw new IllegalArgumentException("Key must decode to exactly 32 bytes (256 bits).");
            }
            try {
                return new SecretKeySpec(keyBytes, "AES");
            } finally {
                Arrays.fill(keyBytes, (byte) 0);
            }
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(
                    "Key must be valid Base64 encoding of exactly 32 bytes (256 bits).", e);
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

    
}
