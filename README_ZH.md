# IoTDB Tree ORM

[English](README.md) | 中文

一个支持 Tree 与表模型的 JDBC ORM 提供者：按模型生成 SQL、绑定命名参数、把查询结果映射到 Java 字段，并提供 Spring Boot 自动配置。

[![CI](https://github.com/iotdb-ecosystem/iotdb-tree-orm/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/iotdb-ecosystem/iotdb-tree-orm/actions/workflows/ci.yml)

## 功能说明

- 生成 Tree 模型语句（`select ... from <device>`、`insert into <device>`）和表模型语句（`select ... from <table>`、`insert into <table>`），并通过连接池的 JDBC 连接执行。
- 用 `TreeStatementGenerator` 把 `#{name}` 占位符展开为 JDBC 占位符、绑定参数、展开集合，空集合转换为 `NULL`。
- 把结果列映射到实体字段；`ts`、`time` 或 `timestamp` 字段承载时间戳。
- 使用 `TableEntity` 和 `@TableTag` 映射表标签；其他非空实体字段作为数据列写入。
- 执行前按模型校验查询规则；表查询支持过滤、分组、排序、limit 和 offset，不支持时间窗口分组。

## 兼容性

| 服务端版本 | 数据模型 | 协议 | JDK |
|---|---|---|---|
| 2.x | Tree 与表模型 | JDBC | Java 8 及以上 |

- Spring Boot 2.3.7 自动配置是可选的：也可以通过 `TreeModel`、`TreeQuery`、`TreeStatementGenerator` 把本库当作普通依赖使用。
- HikariCP 3.4.5 提供连接池；所有配置项都位于 `treeorm` 前缀下。

## 构建

前置条件：JDK 8 及以上、Maven 3.8 及以上。CI 使用 Temurin 8 构建。

```sh
git clone https://github.com/iotdb-ecosystem/iotdb-tree-orm.git
cd iotdb-tree-orm
mvn -B -ntp verify
```

构建产出 `target/iotdb-tree-orm-1.0.0.jar`。

## 测试

```sh
mvn -B -ntp verify
```

单元测试覆盖 SQL 生成、命名参数展开、实体映射与连接池配置；不需要服务器实例，这正是 CI 执行的命令。有关模型的结论都是对照生成的 SQL 验证的，而不是对照真实服务器。

## 配置

| 配置项 | 默认值 | 含义 |
|---|---|---|
| `treeorm.url` | `jdbc:iotdb://127.0.0.1:6667/` | JDBC 端点 |
| `treeorm.database` | 空 | 用于短设备路径的数据库路径 |
| `treeorm.username`、`treeorm.password` | `root`、`root` | 服务端凭据 |
| `treeorm.driverClassName` | `org.apache.iotdb.jdbc.IoTDBDriver` | JDBC 驱动 |
| `treeorm.minimumIdle` | `1` | 连接池最小空闲连接数 |
| `treeorm.maximumPoolSize` | `10` | 连接池最大连接数 |
| `treeorm.connectionTimeout` | `3000` | 连接超时（毫秒） |
| `treeorm.maxLifetime`、`treeorm.idleTimeout` | `0` | 连接生命周期（毫秒） |

```yaml
treeorm:
  model: tree
  url: jdbc:iotdb://127.0.0.1:6667/
  database: root.factory
  username: root
  password: root
  minimumIdle: 1
  maximumPoolSize: 10
  connectionTimeout: 3000
```

## 使用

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

低于配置数据库的设备路径会相对它解析，完整的 `root.*` 路径则直接使用。任意 `groupBy` 和按非时间列排序都会在执行 SQL 之前被拒绝。

## 表模型

将 `treeorm.model` 设为 `table`，并将 `treeorm.database` 设为数据库标识符。数据源会在 JDBC URL 中选择该数据库并配置表 SQL 方言。使用 ORM 前需预先创建表结构；实体字段和标签注解要与表列对应。

```java
public class Reading extends TableEntity {
    public Long ts;
    @TableTag
    public String site;
    public Double temperature;

    public Reading() { }
}

TreeQuery query = TreeQuery.builder()
    .tableName("readings")
    .startTime(1_700_000_000_000L)
    .endTime(1_700_000_060_000L)
    .groupBy(new String[] {"site"})
    .limit(100)
    .build();

List<Reading> readings = tableModel.executeQuery(Reading.class, query);
```

插入 `TableEntity` 前需设置 `tableName`。时间戳字段会写入 `time` 列；使用 `@TableTag` 标记标签列，其他非空字段作为数据列写入。连接使用配置的数据库名，因此表名本身不需要数据库前缀。

## 项目状态

上游候选项目。计划进入 apache/iotdb-extras；apache/iotdb-extras 的维护者欢迎接收本代码——请提交 issue，我们会转移代码或共同维护。

## 许可证

Apache-2.0，详见 [LICENSE](LICENSE)。

