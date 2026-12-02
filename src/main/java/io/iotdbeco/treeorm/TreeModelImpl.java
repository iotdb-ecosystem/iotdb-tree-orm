package io.iotdbeco.treeorm;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

public class TreeModelImpl implements TreeModel {
    private final TreeConnectionProvider connectionProvider;
    private final TreeStatementGenerator statementGenerator;

    public TreeModelImpl(TreeConnectionProvider connectionProvider, TreeStatementGenerator statementGenerator) {
        this.connectionProvider = connectionProvider;
        this.statementGenerator = statementGenerator;
    }

    @Override
    public <T> List<T> executeQuery(Class<T> type, String sql) {
        if (isBlank(sql)) {
            return Collections.emptyList();
        }
        try (Connection connection = connectionProvider.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            return mapResults(type, resultSet);
        } catch (SQLException e) {
            throw new TreeException(e.getMessage(), e);
        }
    }

    @Override
    public <T> List<T> executeQuery(Class<T> type, TreeStatement query) {
        if (query == null || isBlank(query.getSql())) {
            return Collections.emptyList();
        }
        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(query.getSql())) {
            bind(statement, query.getParameters());
            try (ResultSet resultSet = statement.executeQuery()) {
                return mapResults(type, resultSet);
            }
        } catch (SQLException e) {
            throw new TreeException(e.getMessage(), e);
        }
    }

    @Override
    public <T> List<T> executeQuery(Class<T> type, TreeQuery query) {
        return executeQuery(type, statementGenerator.generateSelect(type, query));
    }

    @Override
    public <T> T executeQueryOne(Class<T> type, String sql) {
        List<T> results = executeQuery(type, sql);
        return results.isEmpty() ? newEntity(type) : results.get(0);
    }

    @Override
    public <T> T executeQueryOne(Class<T> type, TreeStatement query) {
        List<T> results = executeQuery(type, query);
        return results.isEmpty() ? newEntity(type) : results.get(0);
    }

    @Override
    public <T> T executeQueryOne(Class<T> type, TreeQuery query) {
        return executeQueryOne(type, statementGenerator.generateSelect(type, query));
    }

    @Override
    public int executeInsert(Object object) {
        return executeInsertPlans(Collections.singletonList(object));
    }

    @Override
    public int executeInsert(Collection<?> objects) {
        if (objects == null || objects.isEmpty()) {
            return 0;
        }
        return executeInsertPlans(objects);
    }

    private int executeInsertPlans(Collection<?> objects) {
        int affectedRows = 0;
        try (Connection connection = connectionProvider.getConnection()) {
            for (Object object : objects) {
                try (Statement statement = connection.createStatement()) {
                    affectedRows += Math.max(statement.executeUpdate(statementGenerator.generateInsert(object)), 0);
                }
            }
        } catch (SQLException e) {
            throw new TreeException(e.getMessage(), e);
        }
        return affectedRows;
    }

    private static void bind(PreparedStatement statement, List<Object> parameters) throws SQLException {
        for (int index = 0; index < parameters.size(); index++) {
            statement.setObject(index + 1, parameters.get(index));
        }
    }

    private static <T> List<T> mapResults(Class<T> type, ResultSet resultSet) throws SQLException {
        List<T> result = new ArrayList<>();
        ResultSetMetaData metadata = resultSet.getMetaData();
        Field[] fields = dataFields(type);
        while (resultSet.next()) {
            T entity = newEntity(type);
            for (int index = 1; index <= metadata.getColumnCount(); index++) {
                String label = metadata.getColumnLabel(index);
                if (isBlank(label)) {
                    label = metadata.getColumnName(index);
                }
                Field field = findField(fields, label);
                if (field != null) {
                    Object value = resultSet.getObject(index);
                    if (value != null) {
                        try {
                            field.setAccessible(true);
                            field.set(entity, convert(value, field.getType()));
                        } catch (IllegalAccessException | IllegalArgumentException e) {
                            throw new TreeException("Unable to map column " + label + " to " + field.getName(), e);
                        }
                    }
                }
            }
            result.add(entity);
        }
        return result;
    }

    private static Field findField(Field[] fields, String column) {
        if (column == null) {
            return null;
        }
        String leafName = column;
        int pathSeparator = leafName.lastIndexOf('.');
        if (pathSeparator >= 0) {
            leafName = leafName.substring(pathSeparator + 1);
        }
        for (Field field : fields) {
            if (field.getName().equalsIgnoreCase(leafName)
                    || (isTimeColumn(leafName) && isTimeColumn(field.getName()))) {
                return field;
            }
        }
        return null;
    }

    private static Object convert(Object value, Class<?> targetType) {
        if (targetType.isInstance(value)) {
            return value;
        }
        if (targetType == java.time.Instant.class) {
            if (value instanceof java.util.Date) {
                return ((java.util.Date) value).toInstant();
            }
            if (value instanceof Number) {
                return java.time.Instant.ofEpochMilli(((Number) value).longValue());
            }
        }
        if (targetType == java.time.LocalDateTime.class && value instanceof Timestamp) {
            return ((Timestamp) value).toLocalDateTime();
        }
        if (targetType == java.time.LocalDate.class && value instanceof java.sql.Date) {
            return ((java.sql.Date) value).toLocalDate();
        }
        if (targetType == java.util.Date.class && value instanceof Number) {
            return new java.util.Date(((Number) value).longValue());
        }
        if (targetType == Long.class || targetType == long.class) {
            if (value instanceof java.util.Date) {
                return ((java.util.Date) value).getTime();
            }
            if (value instanceof Number) {
                return ((Number) value).longValue();
            }
        }
        if ((targetType == Integer.class || targetType == int.class) && value instanceof Number) {
            return ((Number) value).intValue();
        }
        if ((targetType == Short.class || targetType == short.class) && value instanceof Number) {
            return ((Number) value).shortValue();
        }
        if ((targetType == Double.class || targetType == double.class) && value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        if ((targetType == Float.class || targetType == float.class) && value instanceof Number) {
            return ((Number) value).floatValue();
        }
        if ((targetType == Byte.class || targetType == byte.class) && value instanceof Number) {
            return ((Number) value).byteValue();
        }
        if ((targetType == Boolean.class || targetType == boolean.class) && value instanceof Number) {
            return ((Number) value).intValue() != 0;
        }
        if (targetType == String.class) {
            return value.toString();
        }
        if (targetType == BigDecimal.class && value instanceof Number) {
            return new BigDecimal(value.toString());
        }
        if (targetType == Timestamp.class && value instanceof Number) {
            return new Timestamp(((Number) value).longValue());
        }
        return value;
    }

    private static Field[] dataFields(Class<?> type) {
        List<Field> fields = new ArrayList<>();
        for (Class<?> current = type; current != null && current != TreeEntity.class && current != Object.class;
             current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (!field.isSynthetic() && !Modifier.isStatic(field.getModifiers())) {
                    fields.add(field);
                }
            }
        }
        return fields.toArray(new Field[0]);
    }

    private static boolean isTimeColumn(String name) {
        return "time".equalsIgnoreCase(name) || "timestamp".equalsIgnoreCase(name) || "ts".equalsIgnoreCase(name);
    }

    private static <T> T newEntity(Class<T> type) {
        try {
            Constructor<T> constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new TreeException("Result entities require a no-argument constructor: " + type.getName(), e);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
