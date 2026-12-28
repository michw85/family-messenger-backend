package com.familymessenger.backend.config;

import io.minio.MinioClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Конфигурация MinIO для хранения файлов
 * MinIO configuration for file storage
 */
@Configuration
public class MinioConfig {

    @Value("${minio.url}")
    private String minioUrl;

    @Value("${minio.access-key}")
    private String accessKey;

    @Value("${minio.secret-key}")
    private String secretKey;

    // Для Cloudflare R2 - "auto"; пусто = клиент сам спрашивает регион у сервера
    // "auto" for Cloudflare R2; empty = the client asks the server for the region
    @Value("${minio.region:}")
    private String region;

    /**
     * Создание клиента MinIO для работы с файловым хранилищем
     * Creating MinIO client for file storage operations
     *
     * @return MinioClient
     */
    @Bean
    public MinioClient minioClient() {
        MinioClient.Builder builder = MinioClient.builder()
                .endpoint(minioUrl)
                .credentials(accessKey, secretKey);
        if (!region.isBlank()) {
            builder.region(region);
        }
        return builder.build();
    }
}


