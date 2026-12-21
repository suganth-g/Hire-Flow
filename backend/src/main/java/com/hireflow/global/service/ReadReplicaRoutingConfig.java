package com.hireflow.global.service;

import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;
import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.util.Map;

/**
 * Optional PostgreSQL Primary / Read-Replica routing configuration.
 * Disabled by default (single-node primary). Enable in staging/prod with:
 *   app.database.read-replica.enabled=true
 *   APP_DB_READ_REPLICA_URL=jdbc:postgresql://replica-host:5432/hireflow
 *
 * Note on read-after-write consistency:
 * Only @Transactional(readOnly = true) methods route to the replica. Strong read-after-write
 * paths (auth, payments, tenant membership, RBAC) must use readOnly = false (primary).
 */
@Configuration
@ConditionalOnProperty(name = "app.database.read-replica.enabled", havingValue = "true")
public class ReadReplicaRoutingConfig {

    private static final Logger log = LoggerFactory.getLogger(ReadReplicaRoutingConfig.class);

    public enum DbRole { PRIMARY, REPLICA }

    @Bean
    @Primary
    public DataSource routingDataSource(
            @Value("${spring.datasource.url}") String primaryUrl,
            @Value("${spring.datasource.username}") String username,
            @Value("${spring.datasource.password}") String password,
            @Value("${app.database.read-replica.url}") String replicaUrl,
            @Value("${spring.datasource.hikari.maximum-pool-size:20}") int primaryPoolSize,
            @Value("${app.database.read-replica.maximum-pool-size:20}") int replicaPoolSize) {

        HikariDataSource primary = buildPool("hireflow-primary", primaryUrl, username, password, primaryPoolSize);
        HikariDataSource replica = buildPool("hireflow-replica", replicaUrl, username, password, replicaPoolSize);
        replica.setReadOnly(true);

        AbstractRoutingDataSource routing = new AbstractRoutingDataSource() {
            @Override
            protected Object determineCurrentLookupKey() {
                return TransactionSynchronizationManager.isCurrentTransactionReadOnly()
                        ? DbRole.REPLICA
                        : DbRole.PRIMARY;
            }
        };
        routing.setTargetDataSources(Map.of(DbRole.PRIMARY, primary, DbRole.REPLICA, replica));
        routing.setDefaultTargetDataSource(primary);
        routing.afterPropertiesSet();

        log.info("Read-replica routing enabled: PRIMARY={} REPLICA={}", maskUrl(primaryUrl), maskUrl(replicaUrl));
        return new LazyConnectionDataSourceProxy(routing);
    }

    private HikariDataSource buildPool(String name, String url, String user, String pass, int maxPool) {
        HikariDataSource ds = new HikariDataSource();
        ds.setPoolName(name);
        ds.setJdbcUrl(url);
        ds.setUsername(user);
        ds.setPassword(pass);
        ds.setMaximumPoolSize(Math.max(2, maxPool));
        ds.setMinimumIdle(Math.min(3, maxPool));
        ds.setConnectionTimeout(10_000L);
        ds.setIdleTimeout(300_000L);
        ds.setMaxLifetime(1_800_000L);
        return ds;
    }

    private String maskUrl(String url) {
        int q = url.indexOf('?');
        return q >= 0 ? url.substring(0, q) : url;
    }
}
