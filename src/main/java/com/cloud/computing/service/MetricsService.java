package com.cloud.computing.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
public class MetricsService {

    private final MeterRegistry meterRegistry;

    public MetricsService(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    // Increment API call counter
    public void incrementApiCounter(String endpoint, String method) {
        Counter.builder("api.calls")
                .tag("endpoint", endpoint)
                .tag("method", method)
                .register(meterRegistry)
                .increment();
    }

    // Record API execution time
    public void recordApiTime(String endpoint, String method, long startTime) {
        long duration = System.currentTimeMillis() - startTime;
        Timer.builder("api.response.time")
                .tag("endpoint", endpoint)
                .tag("method", method)
                .register(meterRegistry)
                .record(duration, TimeUnit.MILLISECONDS);
    }

    // Record database query time
    public void recordDbQueryTime(String operation, long startTime) {
        long duration = System.currentTimeMillis() - startTime;
        Timer.builder("db.query.time")
                .tag("operation", operation)
                .register(meterRegistry)
                .record(duration, TimeUnit.MILLISECONDS);
    }

    // Record S3 operation time
    public void recordS3OperationTime(String operation, long startTime) {
        long duration = System.currentTimeMillis() - startTime;
        Timer.builder("s3.operation.time")
                .tag("operation", operation)
                .register(meterRegistry)
                .record(duration, TimeUnit.MILLISECONDS);
    }
}
