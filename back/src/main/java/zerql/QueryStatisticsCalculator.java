package zerql;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ForkJoinPool;
import java.util.stream.Collectors;

public final class QueryStatisticsCalculator {
    private static final int CUSTOM_POOL_PARALLELISM = Math.min(
            64,
            Math.max(2, Runtime.getRuntime().availableProcessors() * 2));
    private static final ForkJoinPool CUSTOM_POOL = new ForkJoinPool(CUSTOM_POOL_PARALLELISM);

    private QueryStatisticsCalculator() {
    }

    public static QueryStatistics iterative(List<Query> queries) {
        long totalTextLength = 0;
        long highPriorityQueryCount = 0;
        Map<QueryLanguage, Long> languageCounts = new EnumMap<>(QueryLanguage.class);
        for (Query query : queries) {
            totalTextLength += query.text().length();
            languageCounts.merge(query.sourceLanguage(), 1L, Long::sum);
            if (query.metadata().priority() >= 4) {
                highPriorityQueryCount++;
            }
        }
        return createStatistics(queries.size(), totalTextLength, languageCounts, highPriorityQueryCount);
    }

    public static QueryStatistics standardStream(List<Query> queries) {
        return standardStream(queries, 0);
    }

    public static QueryStatistics standardStream(List<Query> queries, long delayNanos) {
        return queries.stream().collect(Collectors.teeing(
                Collectors.groupingBy(
                        query -> query.sourceLanguage(delayNanos),
                        () -> new EnumMap<>(QueryLanguage.class),
                        Collectors.counting()),
                Collectors.teeing(
                        Collectors.summingLong(query -> query.text().length()),
                        Collectors.filtering(
                                query -> query.metadata().priority() >= 4,
                                Collectors.counting()),
                        QueryTotals::new),
                (languageCounts, totals) -> createStatistics(
                        queries.size(),
                        totals.totalTextLength(),
                        languageCounts,
                        totals.highPriorityQueryCount())));
    }

    public static QueryStatistics parallelStream(List<Query> queries, long delayNanos) {
        return queries.parallelStream().collect(Collectors.teeing(
                Collectors.groupingByConcurrent(
                        query -> query.sourceLanguage(delayNanos),
                        ConcurrentHashMap::new,
                        Collectors.counting()),
                Collectors.teeing(
                        Collectors.summingLong(query -> query.text().length()),
                        Collectors.filtering(
                                query -> query.metadata().priority() >= 4,
                                Collectors.counting()),
                        QueryTotals::new),
                (languageCounts, totals) -> createStatistics(
                        queries.size(),
                        totals.totalTextLength(),
                        languageCounts,
                        totals.highPriorityQueryCount())));
    }

    public static QueryStatistics customPoolStream(List<Query> queries, long delayNanos) {
        return CUSTOM_POOL.submit(() -> parallelStream(queries, delayNanos)).join();
    }

    public static QueryStatistics customStream(List<Query> queries) {
        return queries.stream().collect(new QueryStatisticsCollector());
    }

    private static QueryStatistics createStatistics(
            long queryCount,
            long totalTextLength,
            Map<QueryLanguage, Long> languageCounts,
            long highPriorityQueryCount) {
        double average = queryCount == 0 ? 0 : (double) totalTextLength / queryCount;
        return new QueryStatistics(queryCount, totalTextLength, average, languageCounts, highPriorityQueryCount);
    }

    private record QueryTotals(long totalTextLength, long highPriorityQueryCount) {
    }
}
