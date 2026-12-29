package com.smarthrms;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;

@EnabledIfEnvironmentVariable(named = "HIR_EN_RUN_DB_CONTEXT_TEST", matches = "true")
@SpringBootTest
class SmarthrmsApplicationTests {
    @Test
    void contextLoads() {}
}