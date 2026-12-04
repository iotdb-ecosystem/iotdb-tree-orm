package io.iotdbeco.treeorm;

public final class TreeQuery {
    private final String devicePath;
    private final String tableName;
    private final Long startTime;
    private final Long endTime;
    private final String[] aggregations;
    private final String[] aggregationAliases;
    private final String[] predicates;
    private final String[] intervals;
    private final String[] groupBy;
    private final String[] orderBy;
    private final String orderDirection;
    private final Integer offset;
    private final Integer limit;

    private TreeQuery(Builder builder) {
        this.devicePath = builder.devicePath;
        this.tableName = builder.tableName;
        this.startTime = builder.startTime;
        this.endTime = builder.endTime;
        this.aggregations = builder.aggregations;
        this.aggregationAliases = builder.aggregationAliases;
        this.predicates = builder.predicates;
        this.intervals = builder.intervals;
        this.groupBy = builder.groupBy;
        this.orderBy = builder.orderBy;
        this.orderDirection = builder.orderDirection;
        this.offset = builder.offset;
        this.limit = builder.limit;
    }

    public static Builder builder() {
        return new Builder();
    }

    public String getDevicePath() { return devicePath; }
    public String getTableName() { return tableName; }
    public Long getStartTime() { return startTime; }
    public Long getEndTime() { return endTime; }
    public String[] getAggregations() { return aggregations; }
    public String[] getAggregationAliases() { return aggregationAliases; }
    public String[] getPredicates() { return predicates; }
    public String[] getIntervals() { return intervals; }
    public String[] getGroupBy() { return groupBy; }
    public String[] getOrderBy() { return orderBy; }
    public String getOrderDirection() { return orderDirection; }
    public Integer getOffset() { return offset; }
    public Integer getLimit() { return limit; }

    public static final class Builder {
        private String devicePath;
        private String tableName;
        private Long startTime;
        private Long endTime;
        private String[] aggregations;
        private String[] aggregationAliases;
        private String[] predicates;
        private String[] intervals;
        private String[] groupBy;
        private String[] orderBy;
        private String orderDirection;
        private Integer offset;
        private Integer limit;

        public Builder devicePath(String value) { this.devicePath = value; return this; }
        public Builder tableName(String value) { this.tableName = value; return this; }
        public Builder startTime(Long value) { this.startTime = value; return this; }
        public Builder endTime(Long value) { this.endTime = value; return this; }
        public Builder aggregations(String[] value) { this.aggregations = value; return this; }
        public Builder aggregationAliases(String[] value) { this.aggregationAliases = value; return this; }
        public Builder predicates(String[] value) { this.predicates = value; return this; }
        public Builder intervals(String[] value) { this.intervals = value; return this; }
        public Builder groupBy(String[] value) { this.groupBy = value; return this; }
        public Builder orderBy(String[] value) { this.orderBy = value; return this; }
        public Builder orderDirection(String value) { this.orderDirection = value; return this; }
        public Builder offset(Integer value) { this.offset = value; return this; }
        public Builder limit(Integer value) { this.limit = value; return this; }
        public TreeQuery build() { return new TreeQuery(this); }
    }
}
