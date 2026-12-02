# IoTDB Tree ORM

A small JDBC ORM provider for Apache IoTDB 2.x Tree data. It generates Tree-model queries and inserts, binds named SQL parameters, maps JDBC result columns to Java fields, and can be registered as a Spring Boot auto-configuration.

## Requirements

- Java 8 or newer
- Maven 3.6 or newer
- Apache IoTDB 2.x JDBC endpoint when running integration workloads

Build and run the offline unit suite:

```sh
mvn -B clean verify
```

## Spring Boot setup

The provider is auto-configured from the `treeorm` prefix. The defaults target a local endpoint; set credentials and the database path for your environment.

```yaml
treeorm:
  url: jdbc:iotdb://127.0.0.1:6667/
  database: root.factory
  username: root
  password: root
  minimumIdle: 1
  maximumPoolSize: 10
  connectionTimeout: 3000
```

Inject `TreeModel` for generated or handwritten SQL. Entity inserts require `TreeEntity` and a `ts`, `time`, or `timestamp` field. Non-null entity fields become measurements. A missing device path is derived from the configured database and entity class name; a short path is resolved below the configured database, while a full `root.*` path is used directly.

```java
public class Reading extends TreeEntity {
    public Long ts;
    public Double temperature;

    public Reading() { }
}

TreeQuery query = TreeQuery.builder()
    .devicePath("sensor_01")
    .startTime(1_700_000_000_000L)
    .endTime(1_700_000_060_000L)
    .orderBy(new String[] {"time"})
    .limit(100)
    .build();

List<Reading> readings = treeModel.executeQuery(Reading.class, query);
```

For handwritten SQL, use `TreeStatementGenerator.prepareSelect` with method parameter metadata and argument values, then pass the returned `TreeStatement` to `TreeModel`. Placeholders use `#{parameterName}`; collection values expand to comma-separated JDBC placeholders, and an empty collection becomes `NULL`. All application-supplied SQL expressions remain the caller's responsibility.

The Tree model has no table-prefix or tag insert semantics. Arbitrary `groupBy` and ordering by non-time columns are rejected; window queries require exactly one interval plus a start and end time. These constraints are validated before SQL is executed.

## Compatibility

This is a standalone API and does not preserve the source project's package names, legacy provider selection, or automatic mapper-package scanning. Use `TreeModel`, `TreeQuery`, `TreeEntity`, and `TreeStatementGenerator` directly. The Tree SQL rules, named-parameter expansion, JDBC binding, entity mapping, connection-pool defaults, and insert literal escaping are retained.
