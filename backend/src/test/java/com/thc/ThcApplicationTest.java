package com.thc;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class ThcApplicationTest extends AbstractMongoIntegrationTest {
    @Test
    void contextLoads() {
    }
}
