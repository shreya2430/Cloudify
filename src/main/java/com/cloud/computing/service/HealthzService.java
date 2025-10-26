package com.cloud.computing.service;

import com.cloud.computing.entity.Healthz;
import com.cloud.computing.exception.DatabaseException;
import com.cloud.computing.repository.HealthzRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HealthzService {

    private static final Logger logger = LoggerFactory.getLogger(HealthzService.class);
    private final HealthzRepository healthzRepository;
    private final MetricsService metricsService;

    public HealthzService(HealthzRepository healthzRepository, MetricsService metricsService) {
        this.healthzRepository = healthzRepository;
        this.metricsService = metricsService;
    }

    @Transactional
    public void recordHealthz() throws DatabaseException {
        Healthz healthz = new Healthz();
        long dbStartTime = System.currentTimeMillis();
        try {
            healthzRepository.save(healthz);
            logger.debug("Healthz record saved successfully");
        } catch (Exception e) {
            logger.error("Database insertion failed during healthz check: ", e);
            throw new DatabaseException("Database insertion failed");
        } finally {
            metricsService.recordDbQueryTime("saveHealthz", dbStartTime);
        }
    }
}