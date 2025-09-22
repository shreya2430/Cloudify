package com.cloud.computing.repository;

import com.cloud.computing.entity.Healthz;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface HealthzRepository extends JpaRepository<Healthz, Long> {

}
