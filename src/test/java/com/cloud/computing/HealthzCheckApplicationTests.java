package com.cloud.computing;

import com.cloud.computing.config.TestMetricsConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(locations = "classpath:application.properties")
@Import(TestMetricsConfig.class)
class HealthzCheckApplicationTests {

    @Test
    void contextLoads() {
    }

}
