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

    /**
     * Increment API call counter
     * Metric name: api.calls.count
     * Tags: endpoint, method
     * Example in CloudWatch: api.calls.count with dimensions [endpoint=/healthz, method=GET]
     */
    public void incrementApiCounter(String endpoint, String method) {
        Counter.builder("api.calls.count")
                .tag("endpoint", endpoint)
                .tag("method", method.toUpperCase())
                .description("Total number of API calls")
                .register(meterRegistry)
                .increment();
    }

    /**
     * Record API execution time
     * Metric name: api.response.time
     * Tags: endpoint, method
     * Example in CloudWatch: api.response.time with dimensions [endpoint=/v1/user, method=POST]
     */
    public void recordApiTime(String endpoint, String method, long startTime) {
        long duration = System.currentTimeMillis() - startTime;

        Timer.builder("api.response.time")
                .tag("endpoint", endpoint)
                .tag("method", method.toUpperCase())
                .description("API response time in milliseconds")
                .register(meterRegistry)
                .record(duration, TimeUnit.MILLISECONDS);
    }

    /**
     * Record database query time
     * Metric name: database.query.time
     * Tags: operation
     * Example in CloudWatch: database.query.time with dimension [operation=SELECT]
     */
    public void recordDbQueryTime(String operation, long startTime) {
        long duration = System.currentTimeMillis() - startTime;

        Timer.builder("database.query.time")
                .tag("operation", operation.toUpperCase())
                .description("Database query execution time in milliseconds")
                .register(meterRegistry)
                .record(duration, TimeUnit.MILLISECONDS);
    }

    /**
     * Record S3 operation time
     * Metric name: s3.operation.time
     * Tags: operation
     * Example in CloudWatch: s3.operation.time with dimension [operation=upload]
     */
    public void recordS3OperationTime(String operation, long startTime) {
        long duration = System.currentTimeMillis() - startTime;

        Timer.builder("s3.operation.time")
                .tag("operation", operation.toLowerCase())
                .description("S3 operation time in milliseconds")
                .register(meterRegistry)
                .record(duration, TimeUnit.MILLISECONDS);
    }

    /**
     * Increment database operation counter
     * Metric name: database.operations.count
     * Tags: operation
     * Example in CloudWatch: database.operations.count with dimension [operation=INSERT]
     */
    public void incrementDbCounter(String operation) {
        Counter.builder("database.operations.count")
                .tag("operation", operation.toUpperCase())
                .description("Total number of database operations")
                .register(meterRegistry)
                .increment();
    }

    /**
     * Increment S3 operation counter
     * Metric name: s3.operations.count
     * Tags: operation
     * Example in CloudWatch: s3.operations.count with dimension [operation=upload]
     */
    public void incrementS3Counter(String operation) {
        Counter.builder("s3.operations.count")
                .tag("operation", operation.toLowerCase())
                .description("Total number of S3 operations")
                .register(meterRegistry)
                .increment();
    }
}