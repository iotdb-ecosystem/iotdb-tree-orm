# IoTDB Tree ORM

[English](README.md) | 中文

一个面向 IoTDB Tree 数据模型的 JDBC ORM 提供者：生成 Tree SQL、绑定命名参数、把查询结果映射到 Java 字段，并提供 Spring Boot 自动配置。

[![CI](https://github.com/iotdb-ecosystem/iotdb-tree-orm/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/iotdb-ecosystem/iotdb-tree-orm/actions/workflows/ci.yml)

## 功能说明

- 生成 Tree 模型语句（`select ... from <device>`、`insert into <device>`），并通过 `TreeModel` 在连接池的 JDBC 连接上执行。
- 用 `TreeStatementGenerator` 把 `#{name}` 占位符展开为 JDBC 占位符、绑定参数、展开集合，空集合转换为 `NULL`。
- 把结果列映射到 `TreeEntity` 子类；`ts`、`time` 或 `timestamp` 字段承载时间戳，非空字段成为测点。
- 执行前校验 Tree 规则：不支持带表名前缀或 tag 的插入、不支持按非时间列排序、窗口查询只允许一个 interval 加起止时间。

## 兼容性

| IoTDB 版本 | 数据模型 | 协议 | JDK |
|---|---|---|---|
| 2.x | Tree | JDBC（`jdbc:iotdb://<host>:6667/`，`iotdb-jdbc` 2.0.6） | Java 8 及以上 |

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

10 个单元测试覆盖 SQL 生成、命名参数展开、实体映射与连接池默认值；不需要 IoTDB 实例，这正是 CI 执行的命令。有关 Tree 模型的结论都是对照生成的 SQL 验证的，而不是对照真实服务器。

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

## 项目状态

上游候选项目。计划进入 apache/iotdb-extras；apache/iotdb-extras 的维护者欢迎接收本代码——请提交 issue，我们会转移代码或共同维护。

## 上游来源

本项目是 [`hxshun/TDengineORM`](https://github.com/hxshun/TDengineORM) 的 Apache IoTDB 对应实现，该上游是面向 TDengine 的 ORM 集成。上游仓未声明可复用的开源协议，因此本项目是面向 Apache IoTDB 独立编写的实现，仅参考上游的功能范围与行为，不含上游代码。

## 许可证

Apache-2.0，详见 [LICENSE](LICENSE)。

