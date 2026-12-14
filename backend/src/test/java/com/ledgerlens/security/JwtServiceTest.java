package com.ledgerlens.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ledgerlens.config.LedgerLensProperties;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

class JwtServiceTest {

    private static SecretKeySpec key(String s) {
        return new SecretKeySpec(s.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    private static LedgerLensProperties props() {
        return new LedgerLensProperties("local", new LedgerLensProperties.Security("x", 30, null, null), null, null, null);
    }

    @Test
    void issuedTokenCarriesSubjectAndRole() {
        var k = key("0123456789abcdef0123456789abcdef");
        JwtService service = new JwtService(new NimbusJwtEncoder(new ImmutableSecret<>(k)), props());
        var issued = service.issue(new AppUser("asha", "hash", Role.ANALYST));

        Jwt jwt = NimbusJwtDecoder.withSecretKey(k).macAlgorithm(MacAlgorithm.HS256).build().decode(issued.token());
        assertThat(jwt.getSubject()).isEqualTo("asha");
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("ANALYST");
        assertThat(issued.expiresAt()).isAfter(jwt.getIssuedAt());
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        JwtService service = new JwtService(
                new NimbusJwtEncoder(new ImmutableSecret<>(key("attacker-key-attacker-key-attacker"))), props());
        String forged = service.issue(new AppUser("eve", "hash", Role.ADMIN)).token();
        var decoder = NimbusJwtDecoder.withSecretKey(key("0123456789abcdef0123456789abcdef")).macAlgorithm(MacAlgorithm.HS256).build();
        assertThatThrownBy(() -> decoder.decode(forged)).isInstanceOf(JwtException.class);
    }
}
