package io.iotdbeco.treeorm;

public class TreeProperties {
    private String driverClassName = "org.apache.iotdb.jdbc.IoTDBDriver";
    private String url = "jdbc:iotdb://127.0.0.1:6667/";
    private String model = "tree";
    private String database = "";
    private String username = "root";
    private String password = "root";
    private Integer minimumIdle = 1;
    private Integer maximumPoolSize = 10;
    private Integer connectionTimeout = 3000;
    private Long maxLifetime = 0L;
    private Long idleTimeout = 0L;

    public String getDriverClassName() { return driverClassName; }
    public void setDriverClassName(String value) { this.driverClassName = value; }
    public String getUrl() { return url; }
    public void setUrl(String value) { this.url = value; }
    public String getModel() { return model; }
    public void setModel(String value) { this.model = value; }
    public String getDatabase() { return database; }
    public void setDatabase(String value) { this.database = value; }
    public String getUsername() { return username; }
    public void setUsername(String value) { this.username = value; }
    public String getPassword() { return password; }
    public void setPassword(String value) { this.password = value; }
    public Integer getMinimumIdle() { return minimumIdle; }
    public void setMinimumIdle(Integer value) { this.minimumIdle = value; }
    public Integer getMaximumPoolSize() { return maximumPoolSize; }
    public void setMaximumPoolSize(Integer value) { this.maximumPoolSize = value; }
    public Integer getConnectionTimeout() { return connectionTimeout; }
    public void setConnectionTimeout(Integer value) { this.connectionTimeout = value; }
    public Long getMaxLifetime() { return maxLifetime; }
    public void setMaxLifetime(Long value) { this.maxLifetime = value; }
    public Long getIdleTimeout() { return idleTimeout; }
    public void setIdleTimeout(Long value) { this.idleTimeout = value; }
}
