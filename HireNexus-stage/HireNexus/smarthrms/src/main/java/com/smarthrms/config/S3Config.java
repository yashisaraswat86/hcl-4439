
package com.smarthrms.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

@Configuration
public class S3Config {

    @Bean
    public S3Client s3Client(
            @Value("${app.aws.access-key}") String accessKey,
            @Value("${app.aws.secret-key}") String secretKey,
            @Value("${app.aws.region}") String region) {

        var builder = S3Client.builder()
                .region(Region.of(region));

        if (!accessKey.isBlank() && !secretKey.isBlank()) {

            builder.credentialsProvider(
                    StaticCredentialsProvider.create(
                            System.getenv("AWS_SESSION_TOKEN") != null && !System.getenv("AWS_SESSION_TOKEN").isBlank()
                                    ? AwsSessionCredentials.create(accessKey, secretKey, System.getenv("AWS_SESSION_TOKEN"))
                                    : AwsBasicCredentials.create(accessKey, secretKey)
                    )
            );

        } else if (!accessKey.isBlank() || !secretKey.isBlank()) {

            throw new IllegalStateException(
                    "Incomplete AWS credentials"
            );

        } else {

            builder.credentialsProvider(
                    DefaultCredentialsProvider.create()
            );
        }

        return builder.build();
    }
}

