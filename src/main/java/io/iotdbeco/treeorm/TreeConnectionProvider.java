package io.iotdbeco.treeorm;

import java.sql.Connection;
import java.sql.SQLException;

public interface TreeConnectionProvider {
    Connection getConnection() throws SQLException;
}
