package com.careeriq.resume.storage.b2;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;

import java.net.URI;
import java.time.Duration;

/**
 * Spring configuration providing the AWS SDK v2 S3Client customized for Backblaze B2.
 * Backblaze B2 is an S3-compatible cloud object storage provider.
 */
@Configuration
public class B2ClientConfig {

    private static final Logger log = LoggerFactory.getLogger(B2ClientConfig.class);

    @Bean("b2S3Client")
    public S3Client b2S3Client(B2Properties b2Properties) {
        if (!b2Properties.isConfigured()) {
            log.info("Backblaze B2 storage credentials not fully configured. Cloud storage will be inactive unless configured.");
            return null;
        }

        String endpoint = b2Properties.getEndpoint().trim();
        String regionStr = b2Properties.getRegion().trim();
        String bucket = b2Properties.getBucket().trim();

        log.info("Initializing Backblaze B2 S3Client with endpoint: {} (Key ID: {}, Bucket: {}, Region: {})",
                endpoint, b2Properties.getMaskedKeyId(), bucket, regionStr);

        S3Configuration s3Config = S3Configuration.builder()
                .pathStyleAccessEnabled(true) // Backblaze B2 S3 API works best with path-style access
                .build();

        return S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(
                                b2Properties.getKeyId().trim(),
                                b2Properties.getApplicationKey().trim()
                        )
                ))
                .region(Region.of(regionStr))
                .serviceConfiguration(s3Config)
                .httpClientBuilder(UrlConnectionHttpClient.builder()
                        .connectionTimeout(Duration.ofSeconds(10))
                        .socketTimeout(Duration.ofSeconds(30)))
                .build();
    }
}
