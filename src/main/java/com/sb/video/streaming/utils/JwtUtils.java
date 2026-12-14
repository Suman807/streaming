package com.sb.video.streaming.utils;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.crypto.SecretKey;

import com.sb.video.streaming.model.User;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@Component
@Getter
public class JwtUtils {

    @Value("${jwt.secret}")
    private String SECRET_KEY;

    @Value("${jwt.AccessTokenExpiration}")
    private long ACCESS_EXPIRATION_TIME;

    @Value("${jwt.RefreshTokenExpiration}")
    private long REFRESH_EXPIRATION_TIME;

    @Value("${jwt.issuer}")
    private String issuer;

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(SECRET_KEY.getBytes());
    }

    private Jws<Claims> parseSignedToken(String token){
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token);
    }

    private String createAccessToken(Map<String, Object> claims, String subject){
        return Jwts.builder()
                .claims(claims)
                .subject(subject)
                .issuer(issuer)
                .header().type("JWT")
                .and()
                .issuedAt(new Date(System.currentTimeMillis()))
                .expiration(new Date(System.currentTimeMillis() + ACCESS_EXPIRATION_TIME))
                .signWith(getSigningKey(), Jwts.SIG.HS256)
                .compact();
    }

    private String createRefreshToken(Claims claims, String jti, String subject){
        return Jwts.builder()
                .id(jti)
                .subject(subject)
                .issuer(issuer)
                .claims(claims)
                .header().type("REFRESH_JWT")
                .and()
                .issuedAt(new Date(System.currentTimeMillis()))
                .expiration(new Date(System.currentTimeMillis() + REFRESH_EXPIRATION_TIME))
                .signWith(getSigningKey(), Jwts.SIG.HS256)
                .compact();
    }

    public String generateToken(String username){
        Map<String, Object> claims = new HashMap<>();
        return createAccessToken(claims, username);
    }

    public String getUsername(String token){
        return parseSignedToken(token).getPayload().getSubject();
    }

    public String generateRefreshToken(String jti, String username){
        return createRefreshToken(null,jti, username);
    }

    public String generateRefreshToken(Claims claims, String jti, String username){
        return createRefreshToken(claims, jti ,username);
    }

    public String getJti(String token){
        return parseSignedToken(token).getPayload().getId();
    }

    public String getUserId(String token){
        return parseSignedToken(token).getPayload().get("userId").toString();
    }

    public boolean isAccessToken(String token){
        return parseSignedToken(token).getHeader().getType().equals("JWT") && (parseSignedToken(token).getPayload().getExpiration() != null);
    }

    public boolean isRefreshToken(String token){
        return parseSignedToken(token).getHeader().getType().equals("REFRESH_JWT")  && (parseSignedToken(token).getPayload().getExpiration() != null);
    }
}
