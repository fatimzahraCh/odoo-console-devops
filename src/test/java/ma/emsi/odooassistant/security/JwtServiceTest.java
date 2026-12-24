package ma.emsi.odooassistant.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import ma.emsi.odooassistant.entity.Role;

@SpringBootTest
class JwtServiceTest {

    @Autowired
    private JwtService jwtService;

    @Test
    void tokenContainsRoleClaim() {
        String token = jwtService.generateToken("admin@example.com", Role.ADMIN);

        assertEquals(Role.ADMIN, jwtService.extractRole(token));
        assertEquals("admin@example.com", jwtService.extractEmail(token));
    }
}
