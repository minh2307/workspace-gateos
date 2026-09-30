package com.smartpark.domain.forecast.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.context.annotation.Primary;
import javax.sql.DataSource;
import io.github.resilience4j.common.retry.configuration.RetryConfigCustomizer;
import com.smartpark.domain.forecast.exception.RetryableGeminiException;
import java.time.Duration;

@Configuration
@EnableConfigurationProperties({ForecastProperties.class, AnalyticsDataSourceProperties.class})
public class ForecastConfiguration {

    @Bean(name = "jdbcTemplate")
    @Primary
    public JdbcTemplate businessJdbcTemplate(@Qualifier("dataSource") DataSource businessDataSource) {
        return new JdbcTemplate(businessDataSource);
    }

    @Bean
    public RetryConfigCustomizer geminiForecastRetryCustomizer(ForecastProperties properties) {
        return RetryConfigCustomizer.of("geminiForecast", builder -> builder
                .maxAttempts(properties.getGemini().getMaxRetry() + 1)
                .waitDuration(Duration.ofMillis(300))
                .retryOnException(RetryableGeminiException.class::isInstance));
    }

    /**
     * Deliberately exposes only JdbcTemplate, not a second DataSource bean. This preserves
     * Spring Boot's primary MySQL auto-configuration while keeping a physically separate pool.
     */
    @Bean(name = "analyticsJdbcTemplate", destroyMethod = "close")
    public JdbcTemplate analyticsJdbcTemplate(AnalyticsDataSourceProperties properties) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(properties.getUrl());
        config.setUsername(properties.getUsername());
        config.setPassword(properties.getPassword());
        boolean h2 = properties.getUrl().startsWith("jdbc:h2:");
        config.setDriverClassName(h2 ? "org.h2.Driver" : "org.postgresql.Driver");
        config.setMaximumPoolSize(properties.getMaximumPoolSize());
        config.setMinimumIdle(0);
        config.setReadOnly(true);
        config.setAutoCommit(true);
        config.setPoolName("analytics-readonly-pool");
        if (!h2) config.setConnectionInitSql("SET default_transaction_read_only = on");
        return new CloseableJdbcTemplate(new HikariDataSource(config));
    }

    static final class CloseableJdbcTemplate extends JdbcTemplate {
        private final HikariDataSource dataSource;
        CloseableJdbcTemplate(HikariDataSource dataSource) { super(dataSource); this.dataSource = dataSource; }
        public void close() { dataSource.close(); }
    }
}
