package com.runtimerangers.ticketresolutionengine.service;


import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

import java.time.Instant;


@Service
public class JwtService {
    private JwtEncoder jwtEncoder;
    private JwtDecoder jwtDecoder;

    @Value("${jwt.expiry:3600}")
    private long jwtExpiration;

    public JwtService(JwtEncoder jwtEncoder, JwtDecoder jwtDecoder){
        this.jwtEncoder = jwtEncoder;
        this.jwtDecoder = jwtDecoder;
    }
    public String generateToken(Long userId,String username,String role){
        Instant now = Instant.now();
        Instant expiry = now.plusSeconds(jwtExpiration);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("ticket-resolution-engine")
                .issuedAt(now)
                .expiresAt(expiry)
                .subject(username)
                .claim("userId", userId)
                .claim("role", role)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header,claims)
        ).getTokenValue();
    }
    //validate jwt token
    public boolean validateToken(String token){
        try{
            Jwt jwt = jwtDecoder.decode(token);
            return jwt.getExpiresAt()!= null && jwt.getExpiresAt().isAfter(Instant.now());
        }catch (JwtException | IllegalArgumentException ex){
            return false;
        }
    }
    //extract username from JWT
    public String extractUsername(String token){
        return jwtDecoder.decode(token).getSubject();
    }
    //Extract user ID from JWT
    public Long extractUserId(String token){
        return jwtDecoder.decode(token).getClaim("userId");

    }
    public String extractRole(String token){
        return jwtDecoder.decode(token).getClaim("role");
    }
}
