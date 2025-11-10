package com.cloud.computing.config;

import com.cloud.computing.service.SnsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doNothing;
import static org.mockito.ArgumentMatchers.anyString;

@TestConfiguration
public class TestSnsConfig {

    private static final Logger logger = LoggerFactory.getLogger(TestSnsConfig.class);

    @Bean
    @Primary
    public SnsService snsService() {
        logger.info("Creating mock SnsService for tests");
        SnsService mockSnsService = mock(SnsService.class);

        // Configure the mock to do nothing when methods are called
        doNothing().when(mockSnsService)
                .publishUserVerificationMessage(anyString(), anyString(), anyString());

        return mockSnsService;
    }
}