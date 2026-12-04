package io.iotdbeco.treeorm;

import com.zaxxer.hikari.HikariConfig;
import org.junit.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class TreeModelImplTest {
    @Test
    public void bindsPreparedQueryAndMapsTreeColumnsToEntity() {
        AtomicReference<String> sql = new AtomicReference<>();
        List<Object> boundValues = new ArrayList<>();
        TreeModelImpl model = model(sql, boundValues, queryResultSet());

        List<Reading> results = model.executeQuery(Reading.class,
                new TreeStatement("SELECT * FROM root.factory.device_01 WHERE time > ?", Arrays.<Object>asList(123L)));

        assertEquals("SELECT * FROM root.factory.device_01 WHERE time > ?", sql.get());
        assertEquals(Arrays.<Object>asList(123L), boundValues);
        assertEquals(1, results.size());
        assertEquals(Long.valueOf(1_794_000_000_000L), results.get(0).ts);
        assertEquals(Double.valueOf(21.5d), results.get(0).temperature);
    }

    @Test
    public void executesEscapedTreeInsert() {
        AtomicReference<String> sql = new AtomicReference<>();
        List<Object> boundValues = new ArrayList<>();
        TreeModelImpl model = model(sql, boundValues, emptyResultSet());
        Reading reading = new Reading();
        reading.setDevicePath("root.factory.device_01");
        reading.ts = 123L;
        reading.temperature = 21.5d;
        reading.note = "O'Brien";

        int updated = model.executeInsert(reading);

        assertEquals(1, updated);
        assertEquals("INSERT INTO root.factory.device_01(time, temperature, note) VALUES (123, 21.5, 'O\\'Brien')", sql.get());
        assertEquals(new ArrayList<Object>(), boundValues);
    }

    @Test
    public void usesTreeDriverDefaultsWithoutLegacyHealthQuery() {
        HikariConfig config = new TreeDataSourceFactory().createConfig(new TreeProperties());

        assertEquals("org.apache.iotdb.jdbc.IoTDBDriver", config.getDriverClassName());
        assertEquals("jdbc:iotdb://127.0.0.1:6667/", config.getJdbcUrl());
        assertEquals("root", config.getUsername());
        assertEquals("root", config.getPassword());
        assertNull(config.getConnectionTestQuery());
    }

    @Test
    public void configuresTableDialectAndDatabaseInJdbcUrl() {
        TreeProperties properties = new TreeProperties();
        properties.setModel("table");
        properties.setDatabase("factory");

        HikariConfig config = new TreeDataSourceFactory().createConfig(properties);

        assertEquals("jdbc:iotdb://127.0.0.1:6667/factory", config.getJdbcUrl());
        assertEquals("table", config.getDataSourceProperties().getProperty("sql_dialect"));
    }

    @Test
    public void selectsTableModelImplementationFromProperties() {
        TreeProperties properties = new TreeProperties();
        properties.setModel("table");
        TreeStatementGenerator generator = new TreeStatementGenerator(properties);

        TreeModel model = new TreeAutoConfiguration().treeModel(() -> null, generator);

        assertTrue(model instanceof TableModelImpl);
    }

    @Test
    public void executesTableInsertThroughConfiguredModel() {
        AtomicReference<String> sql = new AtomicReference<>();
        List<Object> boundValues = new ArrayList<>();
        TreeProperties properties = new TreeProperties();
        properties.setModel("table");
        TreeModelImpl model = model(sql, boundValues, emptyResultSet(), properties);
        TableReading reading = new TableReading();
        reading.setTableName("readings");
        reading.ts = 123L;
        reading.site = "plant_01";
        reading.temperature = 21.5d;

        assertEquals(1, model.executeInsert(reading));
        assertEquals("INSERT INTO readings(time, site, temperature) VALUES (123, 'plant_01', 21.5)", sql.get());
        assertEquals(new ArrayList<Object>(), boundValues);
    }

    private static TreeModelImpl model(AtomicReference<String> sql, List<Object> boundValues, ResultSet resultSet) {
        TreeProperties properties = new TreeProperties();
        properties.setDatabase("root.factory");
        return model(sql, boundValues, resultSet, properties);
    }

    private static TreeModelImpl model(AtomicReference<String> sql, List<Object> boundValues, ResultSet resultSet,
                                       TreeProperties properties) {
        TreeConnectionProvider connectionProvider = () -> proxy(Connection.class, (proxy, method, args) -> {
            if ("prepareStatement".equals(method.getName())) {
                sql.set((String) args[0]);
                return preparedStatement(boundValues, resultSet);
            }
            if ("createStatement".equals(method.getName())) {
                return statement(sql, resultSet);
            }
            return null;
        });
        return new TreeModelImpl(connectionProvider, new TreeStatementGenerator(properties));
    }

    private static PreparedStatement preparedStatement(List<Object> boundValues, ResultSet resultSet) {
        return proxy(PreparedStatement.class, (proxy, method, args) -> {
            if ("setObject".equals(method.getName())) {
                int index = (Integer) args[0];
                while (boundValues.size() < index) {
                    boundValues.add(null);
                }
                boundValues.set(index - 1, args[1]);
                return null;
            }
            if ("executeQuery".equals(method.getName())) {
                return resultSet;
            }
            if ("executeUpdate".equals(method.getName())) {
                return 1;
            }
            return null;
        });
    }

    private static Statement statement(AtomicReference<String> sql, ResultSet resultSet) {
        return proxy(Statement.class, (proxy, method, args) -> {
            if ("executeQuery".equals(method.getName())) return resultSet;
            if ("executeUpdate".equals(method.getName())) {
                sql.set((String) args[0]);
                return 1;
            }
            return null;
        });
    }

    private static ResultSet queryResultSet() {
        return resultSet(true);
    }

    private static ResultSet emptyResultSet() {
        return resultSet(false);
    }

    private static ResultSet resultSet(boolean containsRow) {
        AtomicBoolean rowRead = new AtomicBoolean();
        ResultSetMetaData metadata = proxy(ResultSetMetaData.class, (proxy, method, args) -> {
            if ("getColumnCount".equals(method.getName())) {
                return 2;
            }
            if ("getColumnLabel".equals(method.getName()) || "getColumnName".equals(method.getName())) {
                return (Integer) args[0] == 1 ? "Time" : "root.factory.device_01.temperature";
            }
            return null;
        });
        return proxy(ResultSet.class, (proxy, method, args) -> {
            if ("getMetaData".equals(method.getName())) {
                return metadata;
            }
            if ("next".equals(method.getName())) {
                return containsRow && rowRead.compareAndSet(false, true);
            }
            if ("getObject".equals(method.getName())) {
                return (Integer) args[0] == 1 ? new Timestamp(1_794_000_000_000L) : 21.5d;
            }
            return null;
        });
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler);
    }

    public static class Reading extends TreeEntity {
        public Long ts;
        public Double temperature;
        public String note;

        public Reading() {
        }
    }

    public static class TableReading extends TableEntity {
        public Long ts;
        @TableTag
        public String site;
        public Double temperature;

        public TableReading() {
        }
    }
}
