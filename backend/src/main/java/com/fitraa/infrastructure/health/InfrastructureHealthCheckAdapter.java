package com.fitraa.infrastructure.health;

import com.fitraa.application.health.ComponentHealth;
import com.fitraa.application.health.HealthCheckPort;
import com.fitraa.infrastructure.config.S3StorageProperties;
import java.sql.Connection;
import java.sql.PreparedStatement;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;

@Component
public class InfrastructureHealthCheckAdapter implements HealthCheckPort {

    private static final Logger log = LoggerFactory.getLogger(InfrastructureHealthCheckAdapter.class);

    private final DataSource dataSource;
    private final RedisConnectionFactory redisConnectionFactory;
    private final S3Client s3Client;
    private final S3StorageProperties storageProperties;

    public InfrastructureHealthCheckAdapter(
            DataSource dataSource,
            RedisConnectionFactory redisConnectionFactory,
            S3Client s3Client,
            S3StorageProperties storageProperties
    ) {
        this.dataSource = dataSource;
        this.redisConnectionFactory = redisConnectionFactory;
        this.s3Client = s3Client;
        this.storageProperties = storageProperties;
    }

    @Override
    public ComponentHealth checkDatabase() {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT 1")) {
            statement.setQueryTimeout(5);
            statement.execute();
            return ComponentHealth.up("PostgreSQL reachable");
        } catch (Exception ex) {
            log.warn("Database health check failed: {}", ex.getMessage());
            return ComponentHealth.down("PostgreSQL unavailable");
        }
    }

    @Override
    public ComponentHealth checkRedis() {
        try (RedisConnection connection = redisConnectionFactory.getConnection()) {
            String pong = connection.ping();
            if ("PONG".equalsIgnoreCase(pong)) {
                return ComponentHealth.up("Redis reachable");
            }
            return ComponentHealth.down("Unexpected Redis ping response");
        } catch (Exception ex) {
            Throwable root = ex;
            while (root.getCause() != null && root.getCause() != root) {
                root = root.getCause();
            }
            log.warn("Redis health check failed: {} (root cause: {}: {})",
                    ex.getMessage(), root.getClass().getSimpleName(), root.getMessage());
            return ComponentHealth.down("Redis unavailable");
        }
    }

    @Override
    public ComponentHealth checkStorage() {
        try {
            s3Client.headBucket(HeadBucketRequest.builder()
                    .bucket(storageProperties.bucket())
                    .build());
            return ComponentHealth.up("Bucket '" + storageProperties.bucket() + "' accessible");
        } catch (Exception ex) {
            log.warn("Storage health check failed: {}", ex.getMessage());
            return ComponentHealth.down("Object storage unavailable");
        }
    }
}
