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
     * Metric name: csye6225_api_<endpoint>_<method>_count
     * Example: csye6225_api_healthz_get_count
     */
    public void incrementApiCounter(String endpoint, String method) {
        String metricName = String.format("csye6225_api%s_%s_count",
                endpoint.replace("/", "_"),
                method.toLowerCase());

        Counter.builder(metricName)
                .tag("endpoint", endpoint)
                .tag("method", method)
                .description("Number of API calls")
                .register(meterRegistry)
                .increment();
    }

    /**
     * Record API execution time
     * Metric name: csye6225_api_<endpoint>_<method>_duration
     * Example: csye6225_api_healthz_get_duration
     */
    public void recordApiTime(String endpoint, String method, long startTime) {
        long duration = System.currentTimeMillis() - startTime;
        String metricName = String.format("csye6225_api%s_%s_duration",
                endpoint.replace("/", "_"),
                method.toLowerCase());

        Timer.builder(metricName)
                .tag("endpoint", endpoint)
                .tag("method", method)
                .description("API response time in milliseconds")
                .register(meterRegistry)
                .record(duration, TimeUnit.MILLISECONDS);
    }

    /**
     * Record database query time
     * Metric name: csye6225_database_<operation>_duration
     * Example: csye6225_database_select_duration
     */
    public void recordDbQueryTime(String operation, long startTime) {
        long duration = System.currentTimeMillis() - startTime;
        String metricName = String.format("csye6225_database_%s_duration",
                operation.toLowerCase());

        Timer.builder(metricName)
                .tag("operation", operation)
                .description("Database query time in milliseconds")
                .register(meterRegistry)
                .record(duration, TimeUnit.MILLISECONDS);
    }

    /**
     * Record S3 operation time
     * Metric name: csye6225_s3_<operation>_duration
     * Example: csye6225_s3_putobject_duration
     */
    public void recordS3OperationTime(String operation, long startTime) {
        long duration = System.currentTimeMillis() - startTime;
        String metricName = String.format("csye6225_s3_%s_duration",
                operation.toLowerCase());

        Timer.builder(metricName)
                .tag("operation", operation)
                .description("S3 operation time in milliseconds")
                .register(meterRegistry)
                .record(duration, TimeUnit.MILLISECONDS);
    }

    /**
     * Increment database operation counter
     * Metric name: csye6225_database_<operation>_count
     */
    public void incrementDbCounter(String operation) {
        String metricName = String.format("csye6225_database_%s_count",
                operation.toLowerCase());

        Counter.builder(metricName)
                .tag("operation", operation)
                .description("Number of database operations")
                .register(meterRegistry)
                .increment();
    }

    /**
     * Increment S3 operation counter
     * Metric name: csye6225_s3_<operation>_count
     */
    public void incrementS3Counter(String operation) {
        String metricName = String.format("csye6225_s3_%s_count",
                operation.toLowerCase());

        Counter.builder(metricName)
                .tag("operation", operation)
                .description("Number of S3 operations")
                .register(meterRegistry)
                .increment();
    }
}