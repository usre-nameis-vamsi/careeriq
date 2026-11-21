package com.careeriq.resume.storage;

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

@Configuration
public class R2ClientConfig {

    private static final Logger log = LoggerFactory.getLogger(R2ClientConfig.class);

    @Bean("r2S3Client")
    public S3Client r2S3Client(R2Properties r2Properties) {
        if (!r2Properties.isConfigured()) {
            log.info("Cloudflare R2 storage credentials not fully configured. Defaulting to local filesystem storage.");
            return null;
        }

        String endpoint = r2Properties.resolveEndpoint();
        log.info("Initializing Cloudflare R2 S3Client with endpoint: {} (Key ID: {}, Bucket: {})",
                endpoint, r2Properties.getMaskedAccessKeyId(), r2Properties.getBucketName());

        S3Configuration s3Config = S3Configuration.builder()
                .pathStyleAccessEnabled(true) // Cloudflare R2 requires path-style access
                .build();

        return S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(
                                r2Properties.getAccessKeyId().trim(),
                                r2Properties.getSecretAccessKey().trim()
                        )
                ))
                .region(Region.of("auto")) // Cloudflare R2 standard region identifier
                .serviceConfiguration(s3Config)
                .httpClientBuilder(UrlConnectionHttpClient.builder()
                        .connectionTimeout(Duration.ofSeconds(10))
                        .socketTimeout(Duration.ofSeconds(30)))
                .build();
    }
}
