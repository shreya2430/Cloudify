package com.cloud.computing.s3;

import com.cloud.computing.service.MetricsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import jakarta.annotation.PostConstruct;
import java.io.InputStream;
import java.util.UUID;

@Service
public class S3Service {

    private static final Logger logger = LoggerFactory.getLogger(S3Service.class);

    @Value("${aws.s3.bucket.name}")
    private String bucketName;

    @Value("${aws.region}")
    private String region;

    private S3Client s3Client;
    private final MetricsService metricsService;

    public S3Service(MetricsService metricsService) {
        this.metricsService = metricsService;
    }

    @PostConstruct
    public void init() {
        // S3 client uses IAM role from EC2 instance - no credentials needed
        this.s3Client = S3Client.builder()
                .region(Region.of(region))
                .build();
        logger.info("S3Client initialized for region: {} and bucket: {}", region, bucketName);
    }

    /**
     * Upload file to S3
     * @param userId - to partition user's files
     * @param fileName - original file name
     * @param inputStream - file content
     * @param contentType - file MIME type
     * @param contentLength - file size
     * @return S3 key (path)
     */
    public String uploadFile(Long userId, String fileName, InputStream inputStream,
                             String contentType, long contentLength) {
        // Generate unique key: userId/uuid-filename (partitions by user)
        String uniqueFileName = UUID.randomUUID().toString() + "-" + fileName;
        String s3Key = userId + "/" + uniqueFileName;

        PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(s3Key)
                .contentType(contentType)
                .contentLength(contentLength)
                .build();

        long s3StartTime = System.currentTimeMillis();
        try {
            s3Client.putObject(putObjectRequest, RequestBody.fromInputStream(inputStream, contentLength));
            logger.info("S3 putObject successful: key={}, size={} bytes", s3Key, contentLength);
            metricsService.incrementS3Counter("putObject");
        } finally {
            metricsService.recordS3OperationTime("putObject", s3StartTime);
        }

        return s3Key;
    }

    /**
     * Delete file from S3
     * @param s3Key - S3 object key
     */
    public void deleteFile(String s3Key) {
        DeleteObjectRequest deleteObjectRequest = DeleteObjectRequest.builder()
                .bucket(bucketName)
                .key(s3Key)
                .build();

        long s3StartTime = System.currentTimeMillis();
        try {
            s3Client.deleteObject(deleteObjectRequest);
            logger.info("S3 deleteObject successful: key={}", s3Key);
            metricsService.incrementS3Counter("deleteObject");
        } finally {
            metricsService.recordS3OperationTime("deleteObject", s3StartTime);
        }
    }

    /**
     * Get object metadata
     * @param s3Key - S3 object key
     * @return HeadObjectResponse with metadata
     */
    public HeadObjectResponse getObjectMetadata(String s3Key) {
        HeadObjectRequest headObjectRequest = HeadObjectRequest.builder()
                .bucket(bucketName)
                .key(s3Key)
                .build();

        long s3StartTime = System.currentTimeMillis();
        try {
            HeadObjectResponse response = s3Client.headObject(headObjectRequest);
            logger.info("S3 headObject successful: key={}", s3Key);
            return response;
        } finally {
            metricsService.recordS3OperationTime("headObject", s3StartTime);
        }
    }
}