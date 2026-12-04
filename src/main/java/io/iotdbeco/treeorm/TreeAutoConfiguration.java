package io.iotdbeco.treeorm;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;

@Configuration
@ConditionalOnProperty(prefix = "treeorm", name = "enabled", havingValue = "true", matchIfMissing = true)
public class TreeAutoConfiguration {
    @Bean
    @ConfigurationProperties(prefix = "treeorm")
    @ConditionalOnMissingBean(TreeProperties.class)
    public TreeProperties treeProperties() {
        return new TreeProperties();
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean(DataSource.class)
    public HikariDataSource treeDataSource(TreeProperties properties) {
        return new TreeDataSourceFactory().createDataSource(properties);
    }

    @Bean
    @ConditionalOnMissingBean(TreeConnectionProvider.class)
    public TreeConnectionProvider treeConnectionProvider(DataSource dataSource) {
        return dataSource::getConnection;
    }

    @Bean
    @ConditionalOnMissingBean(TreeStatementGenerator.class)
    public TreeStatementGenerator treeStatementGenerator(TreeProperties properties) {
        return new TreeStatementGenerator(properties);
    }

    @Bean
    @ConditionalOnMissingBean(TreeModel.class)
    public TreeModel treeModel(TreeConnectionProvider connectionProvider, TreeStatementGenerator statementGenerator) {
        if (statementGenerator.isTableModel()) {
            return new TableModelImpl(connectionProvider, statementGenerator);
        }
        return new TreeModelImpl(connectionProvider, statementGenerator);
    }
}
