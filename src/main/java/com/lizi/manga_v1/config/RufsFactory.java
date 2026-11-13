package com.lizi.manga_v1.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.net.URI;

/**
 * Rufd配置类
 */
@Configuration
public class RufsFactory {
    @Value("${rufs.url}")
    private String url;

    @Value("${rufs.access-key}")
    private String accessKey;

    @Value("${rufs.secret-key}")
    private String secretKey;

    @Bean
    public S3Client getS3(){

        return S3Client.builder()
                .endpointOverride(URI.create(url)) // RustFS S3 API address
                .region(Region.US_EAST_1) // RustFS default region
                .credentialsProvider(
                        StaticCredentialsProvider.create(
                                AwsBasicCredentials.create(accessKey, secretKey)
                        )
                )
                .forcePathStyle(true)
                .build();
    }

}








