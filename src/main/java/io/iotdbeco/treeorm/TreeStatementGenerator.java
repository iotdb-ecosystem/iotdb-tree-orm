package io.iotdbeco.treeorm;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TreeStatementGenerator {
    private static final Pattern DEVICE_PATH = Pattern.compile("root(?:\\.[A-Za-z_][A-Za-z0-9_]*)+");
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Pattern DURATION = Pattern.compile("[1-9][0-9]*(?:ns|us|ms|s|m|h|d|w)", Pattern.CASE_INSENSITIVE);
    private static final Pattern NAMED_PARAMETER = Pattern.compile("#\\{([^}]+)}");

    private final TreeProperties properties;
    private final TableStatementGenerator tableStatementGenerator;

    public TreeStatementGenerator(TreeProperties properties) {
        if (properties == null) {
            throw new IllegalArgumentException("Properties are required");
        }
        this.properties = properties;
        this.tableStatementGenerator = new TableStatementGenerator(properties);
    }

    public String generateSelect(Class<?> type, TreeQuery query) {
        if (isTableModel()) {
            return tableStatementGenerator.generateSelect(type, query);
        }
        if (type == null || query == null) {
            throw new TreeException("Query type and conditions are required");
        }
        String path = resolvePath(type, query.getDevicePath());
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
                if (isBlank(aggregations[index]) || isBlank(aliases[index]) || !IDENTIFIER.matcher(aliases[index]).matches()) {
                    throw new TreeException("Invalid aggregation expression or alias at index " + index);
                }
                if (index > 0) {
                    sql.append(", ");
                }
                sql.append(aggregations[index]).append(" AS ").append(aliases[index]);
            }
        }
        sql.append(" FROM ").append(path);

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
            throw new TreeException("Arbitrary groupBy is not supported by Tree queries");
        }
        if (query.getIntervals() != null && query.getIntervals().length > 0) {
            if (query.getIntervals().length != 1 || query.getStartTime() == null || query.getEndTime() == null) {
                throw new TreeException("Window queries require one interval, startTime, and endTime");
            }
            String interval = query.getIntervals()[0];
            if (isBlank(interval) || !DURATION.matcher(interval).matches()) {
                throw new TreeException("Invalid window interval: " + interval);
            }
            if (query.getEndTime() <= query.getStartTime()) {
                throw new TreeException("Window endTime must be greater than startTime");
            }
            sql.append(" GROUP BY ([").append(query.getStartTime()).append(", ")
                    .append(query.getEndTime()).append("), ").append(interval).append(')');
        }

        if (query.getOrderBy() != null && query.getOrderBy().length > 0) {
            if (query.getOrderBy().length != 1 || !isTimeName(query.getOrderBy()[0])) {
                throw new TreeException("Tree queries only support ordering by time");
            }
            String order = isBlank(query.getOrderDirection()) ? "ASC" : query.getOrderDirection().trim().toUpperCase();
            if (!"ASC".equals(order) && !"DESC".equals(order)) {
                throw new TreeException("Order direction must be ASC or DESC");
            }
            sql.append(" ORDER BY TIME ").append(order);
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

    public TreeStatement prepareSelect(String sql, Parameter[] parameters, Object[] args) {
        if (sql == null || parameters == null || args == null || parameters.length != args.length) {
            throw new TreeException("SQL, method parameters, and matching argument values are required");
        }
        Map<String, Object> namedValues = new LinkedHashMap<>();
        for (int index = 0; index < parameters.length; index++) {
            namedValues.put(parameters[index].getName(), args[index]);
        }
        Matcher matcher = NAMED_PARAMETER.matcher(sql);
        StringBuffer preparedSql = new StringBuffer();
        List<Object> orderedValues = new ArrayList<>();
        while (matcher.find()) {
            String name = matcher.group(1);
            if (!namedValues.containsKey(name)) {
                throw new TreeException("No method parameter found for placeholder: " + name);
            }
            Object value = namedValues.get(name);
            String replacement;
            if (value instanceof Collection) {
                Collection<?> values = (Collection<?>) value;
                if (values.isEmpty()) {
                    replacement = "NULL";
                } else {
                    List<String> placeholders = new ArrayList<>();
                    for (Object item : values) {
                        placeholders.add("?");
                        orderedValues.add(item);
                    }
                    replacement = String.join(", ", placeholders);
                }
            } else {
                replacement = "?";
                orderedValues.add(value);
            }
            matcher.appendReplacement(preparedSql, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(preparedSql);
        return new TreeStatement(preparedSql.toString(), orderedValues);
    }

    public String generateInsert(Object object) {
        TreeStatement plan = generateInsertPlan(object);
        StringBuilder sql = new StringBuilder();
        int valueIndex = 0;
        for (int index = 0; index < plan.getSql().length(); index++) {
            char character = plan.getSql().charAt(index);
            if (character == '?') {
                sql.append(sqlLiteral(plan.getParameters().get(valueIndex++)));
            } else {
                sql.append(character);
            }
        }
        return sql.toString();
    }

    public String generateInsert(Collection<?> objects) {
        if (objects == null || objects.isEmpty()) {
            return "";
        }
        List<String> statements = new ArrayList<>();
        for (Object object : objects) {
            statements.add(generateInsert(object));
        }
        return String.join("; ", statements);
    }

    public TreeStatement generateInsertPlan(Object object) {
        if (isTableModel()) {
            return tableStatementGenerator.generateInsertPlan(object);
        }
        if (object == null || !(object instanceof TreeEntity)) {
            throw new TreeException("Insert entities must extend TreeEntity");
        }
        TreeEntity entity = (TreeEntity) object;
        String path = resolvePath(object.getClass(), entity.getDevicePath());
        Field timeField = null;
        List<String> columns = new ArrayList<>();
        List<Object> values = new ArrayList<>();
        columns.add("time");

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
                throw new TreeException("Invalid measurement name: " + field.getName());
            }
            try {
                Object value = field.get(object);
                if (value != null) {
                    columns.add(field.getName());
                    values.add(value);
                }
            } catch (IllegalAccessException e) {
                throw new TreeException("Unable to read entity field " + field.getName(), e);
            }
        }
        if (timeField == null) {
            throw new TreeException("Entity must declare a ts, time, or timestamp field");
        }
        try {
            values.add(0, toEpochMillis(timeField.get(object)));
        } catch (IllegalAccessException e) {
            throw new TreeException("Unable to read entity time field", e);
        }
        if (columns.size() == 1) {
            throw new TreeException("Insert entity must have at least one non-null measurement");
        }
        String placeholders = String.join(", ", Collections.nCopies(columns.size(), "?"));
        String insertSql = "INSERT INTO " + path + "(" + String.join(", ", columns) + ") VALUES (" + placeholders + ")";
        return new TreeStatement(insertSql, values);
    }

    private String resolvePath(Class<?> type, String devicePath) {
        String database = properties.getDatabase();
        String candidate;
        if (isBlank(devicePath)) {
            if (isBlank(database)) {
                throw new TreeException("Set database to a path such as root.factory");
            }
            candidate = database.trim() + "." + camelToSnake(type.getSimpleName());
        } else if (devicePath.trim().startsWith("root.")) {
            candidate = devicePath.trim();
        } else if (!isBlank(database)) {
            candidate = database.trim() + "." + devicePath.trim();
        } else {
            throw new TreeException("A full root path is required when database is empty");
        }
        if (!DEVICE_PATH.matcher(candidate).matches()) {
            throw new TreeException("Invalid device path: " + candidate);
        }
        return candidate;
    }

    public boolean isTableModel() {
        return "table".equalsIgnoreCase(properties.getModel() == null ? "" : properties.getModel().trim());
    }

    private static List<Field> dataFields(Class<?> type) {
        List<Field> fields = new ArrayList<>();
        for (Class<?> current = type; current != null && current != TreeEntity.class && current != Object.class;
             current = current.getSuperclass()) {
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
        return name != null && ("ts".equalsIgnoreCase(name)
                || "time".equalsIgnoreCase(name)
                || "timestamp".equalsIgnoreCase(name));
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
