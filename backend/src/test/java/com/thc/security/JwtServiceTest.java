package com.thc.security;

import com.thc.user.User;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private static final String BASE64_SECRET = "VGhjSjIzVGVsZUhlYWx0aENvbm5lY3RTZWN1cmVKV1RTZWNyZXRLZXkyMDI2MjAyNw==";

    @Test
    void generatesAndValidatesJwtTokenForActiveUser() {
        JwtService jwtService = new JwtService(BASE64_SECRET, 3600_000L);
        User user = new User();
        user.setId("u-101");
        user.setEmail("doctor@thc.in");
        user.setFullName("Dr. Test");
        user.setRole(Role.DOCTOR);
        user.setActive(true);
        CustomUserDetails details = new CustomUserDetails(user);

        String token = jwtService.generateToken(details);
        assertThat(jwtService.extractEmail(token)).isEqualTo("doctor@thc.in");
        assertThat(jwtService.isTokenValid(token, details)).isTrue();

        user.setActive(false);
        CustomUserDetails disabled = new CustomUserDetails(user);
        assertThat(jwtService.isTokenValid(token, disabled)).isFalse();
    }
}
