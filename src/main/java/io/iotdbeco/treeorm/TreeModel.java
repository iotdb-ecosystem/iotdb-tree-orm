package io.iotdbeco.treeorm;

import java.util.Collection;
import java.util.List;

public interface TreeModel {
    <T> List<T> executeQuery(Class<T> type, String sql);
    <T> List<T> executeQuery(Class<T> type, TreeStatement statement);
    <T> List<T> executeQuery(Class<T> type, TreeQuery query);
    <T> T executeQueryOne(Class<T> type, String sql);
    <T> T executeQueryOne(Class<T> type, TreeStatement statement);
    <T> T executeQueryOne(Class<T> type, TreeQuery query);
    int executeInsert(Object object);
    int executeInsert(Collection<?> objects);
}
