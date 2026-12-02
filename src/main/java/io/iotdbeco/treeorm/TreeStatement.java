package io.iotdbeco.treeorm;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class TreeStatement {
    private final String sql;
    private final List<Object> parameters;

    public TreeStatement(String sql, List<?> parameters) {
        this.sql = sql;
        this.parameters = Collections.unmodifiableList(new ArrayList<>(parameters));
    }

    public String getSql() { return sql; }
    public List<Object> getParameters() { return parameters; }
}
