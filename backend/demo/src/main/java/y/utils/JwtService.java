package y.utils;

import y.classes.Users;
import io.github.cdimascio.dotenv.Dotenv;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;

public class JwtService {
    private static final Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
    private static final SecretKey SIGNING_KEY = createSigningKey();
    private static final long ACCESS_TOKEN_EXPIRATION_MINUTES = readExpirationMinutes();

    public static String generateAccessToken(Users user) {
        return generateToken(user, "access", ACCESS_TOKEN_EXPIRATION_MINUTES);
    }

    public String generateRefreshToken(Users user) {
        return generateToken(user, "refresh", Math.multiplyExact(ACCESS_TOKEN_EXPIRATION_MINUTES, 24));
    }

    private static String generateToken(Users user, String tokenType, long expirationMinutes) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getUsername())
                .claim("id_user", user.getId_user())
                .claim("id_role", user.getId_role())
                .claim("username", user.getUsername())
                .claim("token_type", tokenType)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(Duration.ofMinutes(expirationMinutes))))
                .signWith(SIGNING_KEY)
                .compact();
    }

    public static boolean validateToken(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        try {
            getClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    public static Claims getClaims(String token) {
        return Jwts.parser()
                .verifyWith(SIGNING_KEY)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private static SecretKey createSigningKey() {
        String secret = dotenv.get("JWT_SECRET");
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET must be configured");
        }
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    private static long readExpirationMinutes() {
        long expirationMinutes = Long.parseLong(dotenv.get("JWT_EXPIRATION", "60"));
        if (expirationMinutes <= 0) {
            throw new IllegalStateException("JWT_EXPIRATION must be greater than zero");
        }
        return expirationMinutes;
    }
}
