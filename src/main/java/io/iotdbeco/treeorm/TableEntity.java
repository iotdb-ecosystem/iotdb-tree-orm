package io.iotdbeco.treeorm;

public class TableEntity extends TreeEntity {
    public String getTableName() {
        return getDevicePath();
    }

    public void setTableName(String tableName) {
        setDevicePath(tableName);
    }
}
