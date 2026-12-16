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

    
}
