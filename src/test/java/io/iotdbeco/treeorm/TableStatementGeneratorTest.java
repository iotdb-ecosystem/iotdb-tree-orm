package io.iotdbeco.treeorm;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class TableStatementGeneratorTest {
    private final TreeStatementGenerator generator = new TreeStatementGenerator(properties());

    @Test
    public void generatesTableSelectWithFiltersGroupingAndOrdering() {
        TreeQuery query = TreeQuery.builder()
                .tableName("readings")
                .startTime(100L)
                .endTime(200L)
                .aggregations(new String[]{"count(*)"})
                .aggregationAliases(new String[]{"reading_count"})
                .groupBy(new String[]{"site"})
                .orderBy(new String[]{"site"})
                .orderDirection("DESC")
                .offset(10)
                .limit(20)
                .build();

        assertEquals("SELECT count(*) AS reading_count FROM readings WHERE time >= 100 AND time <= 200 "
                        + "GROUP BY site ORDER BY site DESC LIMIT 20 OFFSET 10",
                generator.generateSelect(Reading.class, query));
    }

    @Test
    public void generatesTableInsertPlanWithTagAndFieldValues() {
        Reading reading = new Reading();
        reading.setTableName("readings");
        reading.ts = 123L;
        reading.site = "plant_01";
        reading.temperature = 21.5d;

        TreeStatement plan = generator.generateInsertPlan(reading);

        assertEquals("INSERT INTO readings(time, site, temperature) VALUES (?, ?, ?)", plan.getSql());
        assertEquals(Arrays.<Object>asList(123L, "plant_01", 21.5d), plan.getParameters());
        reading.note = "O'Brien";
        assertEquals("INSERT INTO readings(time, site, temperature, note) VALUES (123, 'plant_01', 21.5, 'O\\'Brien')",
                generator.generateInsert(reading));
    }

    @Test
    public void rejectsUnsafeTableNamesAndWindowQueries() {
        assertThrows(() -> generator.generateSelect(Reading.class, TreeQuery.builder()
                .tableName("readings; DROP")
                .build()));
        assertThrows(() -> generator.generateSelect(Reading.class, TreeQuery.builder()
                .tableName("readings")
                .startTime(100L)
                .endTime(200L)
                .intervals(new String[]{"1m"})
                .build()));
    }

    private static TreeProperties properties() {
        TreeProperties properties = new TreeProperties();
        properties.setModel("table");
        properties.setDatabase("factory");
        return properties;
    }

    private static void assertThrows(Runnable action) {
        try {
            action.run();
            fail("Expected a table statement error");
        } catch (TreeException expected) {
            assertTrue(expected.getMessage().length() > 0);
        }
    }

    public static class Reading extends TableEntity {
        public Long ts;
        @TableTag
        public String site;
        public Double temperature;
        public String note;

        public Reading() {
        }
    }
}
