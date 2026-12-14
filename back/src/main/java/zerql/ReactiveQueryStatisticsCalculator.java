package zerql;

import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.core.Observable;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.schedulers.Schedulers;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class ReactiveQueryStatisticsCalculator {
    private static final int MAX_CONCURRENCY = 64;

    private ReactiveQueryStatisticsCalculator() {
    }

    public static Single<QueryStatistics> observable(List<Query> queries, long delayNanos) {
        return Observable.fromIterable(queries)
                .flatMap(
                        query -> Observable.fromCallable(() -> QueryData.from(query, delayNanos))
                                .subscribeOn(Schedulers.io()),
                        false,
                        MAX_CONCURRENCY)
                .collect(Accumulator::new, Accumulator::add)
                .map(Accumulator::toStatistics);
    }

    public static QueryStatistics flowable(int elementCount, long seed, int requestBatchSize) {
        if (elementCount < 0) {
            throw new IllegalArgumentException("Element count must not be negative");
        }
        BackpressureStatisticsSubscriber subscriber = new BackpressureStatisticsSubscriber(requestBatchSize);
        Flowable.<Query, QueryGenerationState>generate(
                        () -> new QueryGenerationState(elementCount, seed),
                        (state, emitter) -> {
                            if (state.hasNext()) {
                                emitter.onNext(state.next());
                            } else {
                                emitter.onComplete();
                            }
                            return state;
                        })
                .subscribeOn(Schedulers.computation())
                .subscribe(subscriber);
        return subscriber.awaitResult();
    }

    private static final class QueryGenerationState {
        private final int elementCount;
        private final long seed;
        private int index;

        private QueryGenerationState(int elementCount, long seed) {
            this.elementCount = elementCount;
            this.seed = seed;
        }

        private boolean hasNext() {
            return index < elementCount;
        }

        private Query next() {
            int currentIndex = index++;
            return QueryGenerator.generateOne(currentIndex + 1L, seed + currentIndex);
        }
    }

    private record QueryData(QueryLanguage language, int textLength, boolean highPriority) {
        private static QueryData from(Query query, long delayNanos) {
            return new QueryData(
                    query.sourceLanguage(delayNanos),
                    query.text().length(),
                    query.metadata().priority() >= 4);
        }
    }

    private static final class Accumulator {
        private long queryCount;
        private long totalTextLength;
        private long highPriorityQueryCount;
        private final Map<QueryLanguage, Long> languageCounts = new EnumMap<>(QueryLanguage.class);

        private void add(QueryData query) {
            queryCount++;
            totalTextLength += query.textLength();
            languageCounts.merge(query.language(), 1L, Long::sum);
            if (query.highPriority()) {
                highPriorityQueryCount++;
            }
        }

        private QueryStatistics toStatistics() {
            double average = queryCount == 0 ? 0 : (double) totalTextLength / queryCount;
            return new QueryStatistics(
                    queryCount,
                    totalTextLength,
                    average,
                    languageCounts,
                    highPriorityQueryCount);
        }
    }
}
