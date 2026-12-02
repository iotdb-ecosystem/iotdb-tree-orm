package io.iotdbeco.treeorm;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class TreeMapperFactoryTest {
    @Test
    public void createsMapperThatExpandsAnnotatedMethodParameters() {
        RecordingModel model = new RecordingModel();
        TreeProperties properties = new TreeProperties();
        properties.setDatabase("root.factory");
        ReadingMapper mapper = TreeMapperFactory.create(
                ReadingMapper.class, model, new TreeStatementGenerator(properties));

        List<Reading> readings = mapper.find(123L, Arrays.asList("cold", "warm"));

        assertTrue(readings.isEmpty());
        assertEquals("select * from root.factory.device where time >= ? and temperature in (?, ?)", model.statement.getSql());
        assertEquals(Arrays.<Object>asList(123L, "cold", "warm"), model.statement.getParameters());
        assertNotNull(mapper.findOne(123L));
        assertEquals("select * from root.factory.device where time = ?", model.statement.getSql());
        assertEquals(Collections.<Object>singletonList(123L), model.statement.getParameters());
    }

    public interface ReadingMapper {
        @TreeSelect("select * from root.factory.device where time >= #{time} and temperature in (#{values})")
        List<Reading> find(Long time, List<String> values);

        @TreeSelect("select * from root.factory.device where time = #{time}")
        Reading findOne(Long time);
    }

    public static class Reading extends TreeEntity {
        public Long ts;
        public Double temperature;

        public Reading() {
        }
    }

    private static class RecordingModel implements TreeModel {
        private TreeStatement statement;

        @Override
        public <T> List<T> executeQuery(Class<T> type, String sql) {
            return Collections.emptyList();
        }

        @Override
        public <T> List<T> executeQuery(Class<T> type, TreeStatement query) {
            statement = query;
            return Collections.emptyList();
        }

        @Override
        public <T> List<T> executeQuery(Class<T> type, TreeQuery query) {
            return Collections.emptyList();
        }

        @Override
        public <T> T executeQueryOne(Class<T> type, String sql) {
            return null;
        }

        @Override
        public <T> T executeQueryOne(Class<T> type, TreeStatement query) {
            statement = query;
            try {
                return type.getDeclaredConstructor().newInstance();
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        }

        @Override
        public <T> T executeQueryOne(Class<T> type, TreeQuery query) {
            return null;
        }

        @Override
        public int executeInsert(Object object) {
            return 0;
        }

        @Override
        public int executeInsert(java.util.Collection<?> objects) {
            return 0;
        }
    }
}
