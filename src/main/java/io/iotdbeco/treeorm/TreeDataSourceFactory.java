package io.iotdbeco.treeorm;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

public class TreeDataSourceFactory {
    public HikariConfig createConfig(TreeProperties properties) {
        if (properties == null) {
            throw new IllegalArgumentException("Properties are required");
        }
        try {
            Class.forName(properties.getDriverClassName());
        } catch (ClassNotFoundException e) {
            throw new TreeException("JDBC driver was not found: " + properties.getDriverClassName(), e);
        }

        HikariConfig config = new HikariConfig();
        config.setDriverClassName(properties.getDriverClassName());
        config.setJdbcUrl(properties.getUrl());
        config.setUsername(properties.getUsername());
        config.setPassword(properties.getPassword());
        config.setMinimumIdle(properties.getMinimumIdle());
        config.setMaximumPoolSize(properties.getMaximumPoolSize());
        config.setConnectionTimeout(properties.getConnectionTimeout());
        config.setMaxLifetime(properties.getMaxLifetime());
        config.setIdleTimeout(properties.getIdleTimeout());
        return config;
    }

    public HikariDataSource createDataSource(TreeProperties properties) {
        return new HikariDataSource(createConfig(properties));
    }
}
