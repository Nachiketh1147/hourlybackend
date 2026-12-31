package com.acme.workreport.security;

import com.acme.workreport.config.AppProperties;
import com.acme.workreport.domain.UserAccount;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class JwtService {

    public record IssuedToken(String token, Instant expiresAt) {
    }

    private final JwtEncoder encoder;
    private final AppProperties props;

    public IssuedToken issue(UserAccount account) {
        // Authentication tokens use real wall-clock time (not the business clock).
        Instant now = Instant.now();
        Instant expiresAt = now.plus(Duration.ofMinutes(props.getSecurity().getJwtTtlMinutes()));
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(account.getEmail().toLowerCase(Locale.ROOT))
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim("roles", List.of(account.getRole().name()))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(token, expiresAt);
    }
}
