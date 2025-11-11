package com.cloud.computing.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.PublishRequest;
import software.amazon.awssdk.services.sns.model.PublishResponse;

import java.util.HashMap;
import java.util.Map;

@Service
public class SnsService {

    private static final Logger logger = LoggerFactory.getLogger(SnsService.class);

    @Value("${aws.sns.topic.arn:}")
    private String snsTopicArn;

    private final SnsClient snsClient;
    private final ObjectMapper objectMapper;

    public SnsService(@Value("${aws.region:us-east-1}") String awsRegion) {
        this.snsClient = SnsClient.builder()
                .region(Region.of(awsRegion))
                .build();
        this.objectMapper = new ObjectMapper();
    }

    /**
     * Publish user verification message to SNS topic
     */
    public void publishUserVerificationMessage(String email, String token, String firstName) {
        if (snsTopicArn == null || snsTopicArn.isBlank()) {
            logger.warn("SNS topic ARN not configured, skipping email notification");
            return;
        }

        try {
            Map<String, String> message = new HashMap<>();
            message.put("email", email);
            message.put("token", token);
            message.put("firstName", firstName != null ? firstName : "");

            String messageJson = objectMapper.writeValueAsString(message);

            PublishRequest publishRequest = PublishRequest.builder()
                    .topicArn(snsTopicArn)
                    .message(messageJson)
                    .subject("User Email Verification")
                    .build();

            PublishResponse response = snsClient.publish(publishRequest);

            logger.info("Published verification message to SNS for email: {}, MessageId: {}",
                    email, response.messageId());

        } catch (Exception e) {
            logger.error("Failed to publish message to SNS for email: {}", email, e);
            // Don't throw - we don't want user creation to fail if SNS fails
        }
    }
}