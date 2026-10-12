package com.rag.edu.common;

import com.rag.edu.config.RagProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Date;
import java.util.HexFormat;

/**
 * JWT 工具(HS256)
 */
@Component
public class JwtUtil {

    private final SecretKey key;
    private final long expireMillis;

    public JwtUtil(RagProperties props) {
        this.key = Keys.hmacShaKeyFor(props.getJwtSecret().getBytes(StandardCharsets.UTF_8));
        this.expireMillis = props.getJwtExpireHours() * 3600_000L;
    }

    public String createToken(LoginUser user, String passwordHash) {
        Date now = new Date();
        return Jwts.builder()
                .subject(user.getUsername())
                .claim("uid", user.getUserId())
                .claim("role", user.getRole())
                .claim("pwd", passwordFingerprint(passwordHash))
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expireMillis))
                .signWith(key)
                .compact();
    }

    /** 解析失败抛出 JwtException/ExpiredJwtException */
    public LoginUser parse(String token) {
        Claims claims = claims(token);
        return new LoginUser(
                claims.get("uid", Long.class),
                claims.getSubject(),
                claims.get("role", Integer.class));
    }

    /** 密码改动或旧令牌缺少指纹时,要求重新登录;令牌不携带 BCrypt 原哈希。 */
    public boolean hasCurrentPassword(String token, String passwordHash) {
        try {
            return passwordHash != null
                    && passwordFingerprint(passwordHash).equals(claims(token).get("pwd", String.class));
        } catch (JwtException e) {
            return false;
        }
    }

    private Claims claims(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }

    private static String passwordFingerprint(String passwordHash) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(passwordHash.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("JVM 未提供标准 SHA-256 算法", e);
        }
    }
}
