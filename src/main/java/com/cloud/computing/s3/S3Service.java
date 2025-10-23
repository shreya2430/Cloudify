package com.cloud.computing.s3;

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

    @Value("${aws.s3.bucket.name}")
    private String bucketName;

    @Value("${aws.region}")
    private String region;

    private S3Client s3Client;

    @PostConstruct
    public void init() {
        // S3 client uses IAM role from EC2 instance - no credentials needed
        this.s3Client = S3Client.builder()
                .region(Region.of(region))
                .build();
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

        s3Client.putObject(putObjectRequest, RequestBody.fromInputStream(inputStream, contentLength));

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

        s3Client.deleteObject(deleteObjectRequest);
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

        return s3Client.headObject(headObjectRequest);
    }
}
