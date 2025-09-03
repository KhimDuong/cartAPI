package com.ShopeeClone.CartAPI.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.SecurityException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

@Component
public class JwtUtil {

    @Value("${app.jwt.public-key}")
    private Resource publicKeyResource;

    private PublicKey publicKey;

    @PostConstruct
    void init() throws Exception {
        try (InputStream is = publicKeyResource.getInputStream()) {
            String keyPem = new String(is.readAllBytes(), StandardCharsets.UTF_8);

            // Bỏ phần header/footer PEM
            String publicKeyPEM = keyPem
                    .replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s", "");

            byte[] keyBytes = Base64.getDecoder().decode(publicKeyPEM);

            X509EncodedKeySpec keySpec = new X509EncodedKeySpec(keyBytes);
            KeyFactory keyFactory = KeyFactory.getInstance("RSA");
            this.publicKey = keyFactory.generatePublic(keySpec);
        }
    }

    // Verify token và trả về Claims nếu hợp lệ
    public Claims validateToken(String token) {
        try {
            return Jwts.parserBuilder()
                    .setSigningKey(publicKey)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
        } catch (ExpiredJwtException e) {
            throw new RuntimeException("JWT hết hạn", e);
        } catch (UnsupportedJwtException e) {
            throw new RuntimeException("JWT không được hỗ trợ", e);
        } catch (MalformedJwtException e) {
            throw new RuntimeException("JWT sai định dạng", e);
        } catch (SecurityException e) {
            throw new RuntimeException("JWT signature không hợp lệ", e);
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("JWT trống", e);
        }
    }

    // Lấy username từ token
    public String getUsernameFromToken(String token) {
        Claims claims = validateToken(token);
        return claims.getSubject();
    }

    // Nếu bạn có roles trong claims thì thêm method này
    public String getRoleFromToken(String token) {
        Claims claims = validateToken(token);
        return claims.get("role", String.class);
    }
}