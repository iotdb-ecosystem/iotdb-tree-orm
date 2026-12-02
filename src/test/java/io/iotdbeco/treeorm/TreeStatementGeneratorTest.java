package io.iotdbeco.treeorm;

import org.junit.Test;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class TreeStatementGeneratorTest {
    private final TreeStatementGenerator generator = new TreeStatementGenerator(properties("root.factory"));

    @Test
    public void generatesSelectWithTimeRangeAndOffsetLimit() {
        TreeQuery query = TreeQuery.builder()
                .devicePath("root.factory.device_01")
                .startTime(100L)
                .endTime(200L)
                .orderBy(new String[]{"ts"})
                .orderDirection("DESC")
                .offset(10)
                .limit(20)
                .build();

        String sql = generator.generateSelect(Reading.class, query);

        assertEquals("SELECT * FROM root.factory.device_01 WHERE time >= 100 AND time <= 200 ORDER BY TIME DESC LIMIT 20 OFFSET 10", sql);
    }

    @Test
    public void generatesWindowQueryOnlyWithExplicitRange() {
        TreeQuery query = TreeQuery.builder()
                .devicePath("device_01")
                .startTime(100L)
                .endTime(200L)
                .intervals(new String[]{"1m"})
                .build();

        String sql = generator.generateSelect(Reading.class, query);

        assertTrue(sql.contains("FROM root.factory.device_01"));
        assertTrue(sql.endsWith("GROUP BY ([100, 200), 1m)"));
    }

    @Test
    public void rejectsUnsupportedTreeQueryOptions() {
        assertThrows(() -> generator.generateSelect(Reading.class, TreeQuery.builder()
                .devicePath("root.factory.device_01")
                .groupBy(new String[]{"site"})
                .build()));
        assertThrows(() -> generator.generateSelect(Reading.class, TreeQuery.builder()
                .devicePath("root.factory.device_01")
                .orderBy(new String[]{"temperature"})
                .build()));
        assertThrows(() -> generator.generateSelect(Reading.class, TreeQuery.builder()
                .devicePath("root.factory.device_01; DROP")
                .build()));
    }

    @Test
    public void generatesParameterizedInsertPlanAndEscapedStatement() {
        Reading reading = new Reading();
        reading.setDevicePath("device_01");
        reading.ts = 123L;
        reading.temperature = 22.5d;

        TreeStatement plan = generator.generateInsertPlan(reading);

        assertEquals("INSERT INTO root.factory.device_01(time, temperature) VALUES (?, ?)", plan.getSql());
        assertEquals(Arrays.<Object>asList(123L, 22.5d), plan.getParameters());
        reading.note = "O'Brien";
        assertEquals("INSERT INTO root.factory.device_01(time, temperature, note) VALUES (123, 22.5, 'O\\'Brien')",
                generator.generateInsert(reading));
    }

    @Test
    public void expandsNamedAndCollectionParametersInSqlOrder() throws Exception {
        Method method = getClass().getDeclaredMethod("query", Long.class, List.class);
        TreeStatement statement = generator.prepareSelect(
                "select * from root.factory.d where time >= #{time} and temperature in (#{values})",
                method.getParameters(), new Object[]{123L, Arrays.asList("cold", "warm")});

        assertEquals("select * from root.factory.d where time >= ? and temperature in (?, ?)", statement.getSql());
        assertEquals(Arrays.<Object>asList(123L, "cold", "warm"), statement.getParameters());
    }

    @Test
    public void representsAnEmptyCollectionAsNull() throws Exception {
        Method method = getClass().getDeclaredMethod("query", Long.class, List.class);
        TreeStatement statement = generator.prepareSelect(
                "select * from root.factory.d where time >= #{time} and temperature in (#{values})",
                method.getParameters(), new Object[]{123L, Collections.emptyList()});

        assertEquals("select * from root.factory.d where time >= ? and temperature in (NULL)", statement.getSql());
        assertEquals(Collections.<Object>singletonList(123L), statement.getParameters());
    }

    private void query(Long time, List<String> values) {
    }

    private static TreeProperties properties(String database) {
        TreeProperties properties = new TreeProperties();
        properties.setDatabase(database);
        return properties;
    }

    private static void assertThrows(Runnable action) {
        try {
            action.run();
            fail("Expected a Tree statement error");
        } catch (TreeException expected) {
            assertTrue(expected.getMessage().length() > 0);
        }
    }

    public static class Reading extends TreeEntity {
        public Long ts;
        public Double temperature;
        public String note;

        public Reading() {
        }
    }
}
