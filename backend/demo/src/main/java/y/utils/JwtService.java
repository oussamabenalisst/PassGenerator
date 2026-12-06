package y.utils;

import y.classes.Users;
import io.github.cdimascio.dotenv.Dotenv;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.util.Date;

public class JwtService {
    private static final Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
    private static final String SECRET_KEY = dotenv.get("JWT_SECRET", "default_secret_key");
    private static final long EXPIRATION_MS = Long.parseLong(dotenv.get("JWT_EXPIRATION", "3600000"));

    public static String generateAccessToken(Users user) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + EXPIRATION_MS);
        return Jwts.builder()
                .subject(user.getUsername())
                .claim("id_user", user.getId_user())
                .claim("id_role", user.getId_role())
                .claim("username", user.getUsername())
                .issuedAt(now)
                .expiration(expiry)
                .signWith(Keys.hmacShaKeyFor(SECRET_KEY.getBytes()))
                .compact();
    }

    public String generateRefreshToken(Users user) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + EXPIRATION_MS * 24);
        return Jwts.builder()
                .subject(user.getUsername())
                .claim("id_user", user.getId_user())
                .claim("id_role", user.getId_role())
                .claim("username", user.getUsername())
                .issuedAt(now)
                .expiration(expiry)
                .signWith(Keys.hmacShaKeyFor(SECRET_KEY.getBytes()))
                .compact();
    }

    public static boolean validateToken(String token) {
        try {
            Jwts.parser()
                    .verifyWith(Keys.hmacShaKeyFor(SECRET_KEY.getBytes()))
                    .build()
                    .parseSignedClaims(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

}
