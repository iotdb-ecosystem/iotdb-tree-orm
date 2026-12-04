package io.iotdbeco.treeorm;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.util.Locale;
import java.util.regex.Pattern;

public class TreeDataSourceFactory {
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    public HikariConfig createConfig(TreeProperties properties) {
        if (properties == null) {
            throw new IllegalArgumentException("Properties are required");
        }
        try {
            Class.forName(properties.getDriverClassName());
        } catch (ClassNotFoundException e) {
            throw new TreeException("JDBC driver was not found: " + properties.getDriverClassName(), e);
        }

        String model = properties.getModel() == null ? "" : properties.getModel().trim().toLowerCase(Locale.ROOT);
        if (!"tree".equals(model) && !"table".equals(model)) {
            throw new IllegalArgumentException("model must be tree or table");
        }

        String jdbcUrl = properties.getUrl();
        if ("table".equals(model)) {
            jdbcUrl = tableUrl(jdbcUrl, tableDatabaseName(properties.getDatabase()));
        }

        HikariConfig config = new HikariConfig();
        config.setDriverClassName(properties.getDriverClassName());
        config.setJdbcUrl(jdbcUrl);
        config.addDataSourceProperty("sql_dialect", model);
        config.setUsername(properties.getUsername());
        config.setPassword(properties.getPassword());
        config.setMinimumIdle(properties.getMinimumIdle());
        config.setMaximumPoolSize(properties.getMaximumPoolSize());
        config.setConnectionTimeout(properties.getConnectionTimeout());
        config.setMaxLifetime(properties.getMaxLifetime());
        config.setIdleTimeout(properties.getIdleTimeout());
        return config;
    }

    private static String tableDatabaseName(String database) {
        String value = database == null ? "" : database.trim();
        if (value.startsWith("root.")) {
            value = value.substring("root.".length());
        }
        if (!IDENTIFIER.matcher(value).matches()) {
            throw new IllegalArgumentException("Table model requires a simple database identifier");
        }
        return value;
    }

    private static String tableUrl(String url, String database) {
        if (url == null || url.trim().isEmpty()) {
            throw new IllegalArgumentException("JDBC URL is required");
        }
        String trimmed = url.trim();
        int queryIndex = trimmed.indexOf('?');
        String address = queryIndex < 0 ? trimmed : trimmed.substring(0, queryIndex);
        String query = queryIndex < 0 ? "" : trimmed.substring(queryIndex);
        int authorityStart = address.indexOf("://");
        int pathStart = authorityStart < 0 ? -1 : address.indexOf('/', authorityStart + 3);
        String prefix;
        if (pathStart < 0) {
            prefix = address + "/";
        } else {
            prefix = address.substring(0, pathStart + 1);
        }
        return prefix + database + query;
    }

    public HikariDataSource createDataSource(TreeProperties properties) {
        return new HikariDataSource(createConfig(properties));
    }
}
