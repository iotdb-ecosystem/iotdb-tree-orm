package io.iotdbeco.treeorm;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

public class TableStatementGenerator {
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    private final TreeProperties properties;

    public TableStatementGenerator(TreeProperties properties) {
        if (properties == null) {
            throw new IllegalArgumentException("Properties are required");
        }
        this.properties = properties;
    }

    public String generateSelect(Class<?> type, TreeQuery query) {
        if (type == null || query == null) {
            throw new TreeException("Query type and conditions are required");
        }
        String table = resolveTable(type, isBlank(query.getTableName()) ? query.getDevicePath() : query.getTableName());
        StringBuilder sql = new StringBuilder("SELECT ");
        String[] aggregations = query.getAggregations();
        if (aggregations == null || aggregations.length == 0) {
            sql.append('*');
        } else {
            String[] aliases = query.getAggregationAliases();
            if (aliases == null || aliases.length != aggregations.length) {
                throw new TreeException("Aggregation aliases must match aggregation expressions");
            }
            for (int index = 0; index < aggregations.length; index++) {
                if (isBlank(aggregations[index]) || isBlank(aliases[index])
                        || !IDENTIFIER.matcher(aliases[index]).matches()) {
                    throw new TreeException("Invalid aggregation expression or alias at index " + index);
                }
                if (index > 0) {
                    sql.append(", ");
                }
                sql.append(aggregations[index]).append(" AS ").append(aliases[index]);
            }
        }
        sql.append(" FROM ").append(table);

        List<String> predicates = new ArrayList<>();
        if (query.getStartTime() != null) {
            predicates.add("time >= " + query.getStartTime());
        }
        if (query.getEndTime() != null) {
            predicates.add("time <= " + query.getEndTime());
        }
        if (query.getPredicates() != null) {
            for (String predicate : query.getPredicates()) {
                if (isBlank(predicate)) {
                    throw new TreeException("Additional predicates cannot be blank");
                }
                predicates.add(predicate);
            }
        }
        if (!predicates.isEmpty()) {
            sql.append(" WHERE ").append(String.join(" AND ", predicates));
        }

        if (query.getGroupBy() != null && query.getGroupBy().length > 0) {
            List<String> columns = validatedColumns(query.getGroupBy(), "groupBy");
            sql.append(" GROUP BY ").append(String.join(", ", columns));
        }
        if (query.getIntervals() != null && query.getIntervals().length > 0) {
            throw new TreeException("Time-window queries are not supported by table statements");
        }
        if (query.getOrderBy() != null && query.getOrderBy().length > 0) {
            List<String> columns = validatedColumns(query.getOrderBy(), "orderBy");
            String order = isBlank(query.getOrderDirection()) ? "ASC" : query.getOrderDirection().trim().toUpperCase();
            if (!"ASC".equals(order) && !"DESC".equals(order)) {
                throw new TreeException("Order direction must be ASC or DESC");
            }
            sql.append(" ORDER BY ").append(String.join(", ", columns)).append(' ').append(order);
        }
        if (query.getOffset() != null && query.getLimit() == null) {
            throw new TreeException("Offset requires a limit");
        }
        if (query.getOffset() != null && query.getOffset() < 0) {
            throw new TreeException("Offset cannot be negative");
        }
        if (query.getLimit() != null) {
            if (query.getLimit() <= 0) {
                throw new TreeException("Limit must be greater than zero");
            }
            sql.append(" LIMIT ").append(query.getLimit());
            if (query.getOffset() != null && query.getOffset() > 0) {
                sql.append(" OFFSET ").append(query.getOffset());
            }
        }
        return sql.toString();
    }

    public TreeStatement generateInsertPlan(Object object) {
        if (!(object instanceof TableEntity)) {
            throw new TreeException("Table inserts require a TableEntity");
        }
        TableEntity entity = (TableEntity) object;
        String table = resolveTable(object.getClass(),
                isBlank(entity.getTableName()) ? entity.getDevicePath() : entity.getTableName());
        Field timeField = null;
        List<String> columns = new ArrayList<>();
        List<Object> values = new ArrayList<>();
        columns.add("time");
        boolean hasDataValue = false;

        for (Field field : dataFields(object.getClass())) {
            field.setAccessible(true);
            if (isTimeName(field.getName())) {
                if (timeField != null) {
                    throw new TreeException("Entity declares more than one time field");
                }
                timeField = field;
                continue;
            }
            if (!IDENTIFIER.matcher(field.getName()).matches()) {
                throw new TreeException("Invalid table column name: " + field.getName());
            }
            try {
                Object value = field.get(object);
                if (field.isAnnotationPresent(TableTag.class) && value == null) {
                    throw new TreeException("Table tag values cannot be null: " + field.getName());
                }
                if (field.isAnnotationPresent(TableTag.class) && !(value instanceof CharSequence)) {
                    throw new TreeException("Table tag values must be strings: " + field.getName());
                }
                if (value != null) {
                    columns.add(field.getName());
                    values.add(value);
                    hasDataValue = true;
                }
            } catch (IllegalAccessException e) {
                throw new TreeException("Unable to read entity field " + field.getName(), e);
            }
        }
        if (timeField == null) {
            throw new TreeException("Entity must declare a ts, time, or timestamp field");
        }
        if (!hasDataValue) {
            throw new TreeException("Insert entity must have at least one non-null table column");
        }
        try {
            values.add(0, toEpochMillis(timeField.get(object)));
        } catch (IllegalAccessException e) {
            throw new TreeException("Unable to read entity time field", e);
        }
        String placeholders = String.join(", ", Collections.nCopies(columns.size(), "?"));
        String sql = "INSERT INTO " + table + "(" + String.join(", ", columns) + ") VALUES (" + placeholders + ")";
        return new TreeStatement(sql, values);
    }

    private String resolveTable(Class<?> type, String tableName) {
        String candidate = isBlank(tableName) ? camelToSnake(type.getSimpleName()) : tableName.trim();
        if (!IDENTIFIER.matcher(candidate).matches()) {
            throw new TreeException("Invalid table name: " + candidate);
        }
        return candidate;
    }

    private static List<String> validatedColumns(String[] columns, String option) {
        List<String> result = new ArrayList<>();
        for (String column : columns) {
            if (isBlank(column) || !IDENTIFIER.matcher(column.trim()).matches()) {
                throw new TreeException("Invalid " + option + " column: " + column);
            }
            result.add(column.trim());
        }
        return result;
    }

    private static List<Field> dataFields(Class<?> type) {
        List<Field> fields = new ArrayList<>();
        for (Class<?> current = type; current != null && current != TableEntity.class
                && current != TreeEntity.class && current != Object.class; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (!field.isSynthetic() && !Modifier.isStatic(field.getModifiers())) {
                    fields.add(field);
                }
            }
        }
        return fields;
    }

    private static long toEpochMillis(Object value) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        if (value instanceof java.util.Date) {
            return ((java.util.Date) value).getTime();
        }
        if (value instanceof java.time.Instant) {
            return ((java.time.Instant) value).toEpochMilli();
        }
        throw new TreeException("Entity time must be numeric, Date, or Instant");
    }

    private static String sqlLiteral(Object value) {
        if (value instanceof Number || value instanceof Boolean) {
            return value.toString();
        }
        if (value instanceof CharSequence || value instanceof Character) {
            return "'" + value.toString().replace("\\", "\\\\").replace("'", "\\'") + "'";
        }
        if (value instanceof java.util.Date) {
            return Long.toString(((java.util.Date) value).getTime());
        }
        if (value instanceof java.time.Instant) {
            return Long.toString(((java.time.Instant) value).toEpochMilli());
        }
        throw new TreeException("Cannot render insert literal for " + value.getClass().getName());
    }

    private static boolean isTimeName(String name) {
        return "ts".equalsIgnoreCase(name) || "time".equalsIgnoreCase(name)
                || "timestamp".equalsIgnoreCase(name);
    }

    private static String camelToSnake(String value) {
        StringBuilder result = new StringBuilder();
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (Character.isUpperCase(character) && index > 0) {
                result.append('_');
            }
            result.append(Character.toLowerCase(character));
        }
        return result.toString();
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
