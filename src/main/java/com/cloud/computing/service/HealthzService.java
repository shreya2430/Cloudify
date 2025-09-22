package com.cloud.computing.service;

import com.cloud.computing.entity.Healthz;
import com.cloud.computing.exception.DatabaseException;
import com.cloud.computing.repository.HealthzRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
public class HealthzService {
    private final HealthzRepository healthzRepository;

    public HealthzService(HealthzRepository healthzRepository) {
        this.healthzRepository = healthzRepository;
    }

    @Transactional
    public void recordHealthz() throws DatabaseException {
        Healthz healthz = new Healthz();
        try{
            healthzRepository.save(healthz);
        } catch (Exception e) {
            throw new DatabaseException("Database insertion failed");
        }
    }

}
