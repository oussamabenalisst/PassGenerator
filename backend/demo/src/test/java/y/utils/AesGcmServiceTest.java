package y.utils;

import org.junit.Test;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.util.Base64;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;

public class AesGcmServiceTest {

    @Test
    public void encryptsAndDecryptsPlaintext() {
        AesGcmService service = new AesGcmService(randomAes256Key());
        String plaintext = "Sensitive data";

        assertEquals(plaintext, service.decrypt(service.encrypt(plaintext)));
    }

    @Test
    public void usesANewIvForEachEncryption() {
        AesGcmService service = new AesGcmService(randomAes256Key());

        assertNotEquals(service.encrypt("same"), service.encrypt("same"));
    }

    @Test
    public void rejectsTamperedCiphertext() {
        AesGcmService service = new AesGcmService(randomAes256Key());
        String[] parts = service.encrypt("Sensitive data").split(":", -1);
        byte[] ciphertext = Base64.getDecoder().decode(parts[2]);
        ciphertext[0] ^= 1;
        String tamperedPayload = parts[0] + ":" + parts[1] + ":"
                + Base64.getEncoder().encodeToString(ciphertext);

        assertThrows(IllegalArgumentException.class, () -> service.decrypt(tamperedPayload));
    }

    @Test
    public void rejectsInvalidKeyLength() {
        SecretKey invalidKey = new SecretKeySpec(new byte[16], "AES");

        assertThrows(IllegalArgumentException.class, () -> new AesGcmService(invalidKey));
    }

    @Test
    public void rejectsInvalidPayloadFormat() {
        AesGcmService service = new AesGcmService(randomAes256Key());

        assertThrows(IllegalArgumentException.class, () -> service.decrypt("v2:invalid"));
        assertThrows(IllegalArgumentException.class, () -> service.decrypt("v1:AA==:AA=="));
    }

    private static SecretKey randomAes256Key() {
        byte[] keyBytes = new byte[32];
        new SecureRandom().nextBytes(keyBytes);
        return new SecretKeySpec(keyBytes, "AES");
    }
}
