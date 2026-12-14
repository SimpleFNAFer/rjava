package zerql;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.reactivestreams.Subscriber;
import org.reactivestreams.Subscription;

public final class BackpressureStatisticsSubscriber implements Subscriber<Query> {
    private final int requestBatchSize;
    private final CompletableFuture<QueryStatistics> result = new CompletableFuture<>();
    private final Map<QueryLanguage, Long> languageCounts = new EnumMap<>(QueryLanguage.class);
    private Subscription subscription;
    private int remainingInBatch;
    private long queryCount;
    private long totalTextLength;
    private long highPriorityQueryCount;

    public BackpressureStatisticsSubscriber(int requestBatchSize) {
        if (requestBatchSize < 1) {
            throw new IllegalArgumentException("Request batch size must be positive");
        }
        this.requestBatchSize = requestBatchSize;
    }

    @Override
    public void onSubscribe(Subscription subscription) {
        if (this.subscription != null) {
            subscription.cancel();
            return;
        }
        this.subscription = subscription;
        remainingInBatch = requestBatchSize;
        subscription.request(requestBatchSize);
    }

    @Override
    public void onNext(Query query) {
        queryCount++;
        totalTextLength += query.text().length();
        languageCounts.merge(query.sourceLanguage(), 1L, Long::sum);
        if (query.metadata().priority() >= 4) {
            highPriorityQueryCount++;
        }
        remainingInBatch--;
        if (remainingInBatch == 0) {
            remainingInBatch = requestBatchSize;
            subscription.request(requestBatchSize);
        }
    }

    @Override
    public void onError(Throwable throwable) {
        result.completeExceptionally(throwable);
    }

    @Override
    public void onComplete() {
        double average = queryCount == 0 ? 0 : (double) totalTextLength / queryCount;
        result.complete(new QueryStatistics(
                queryCount,
                totalTextLength,
                average,
                languageCounts,
                highPriorityQueryCount));
    }

    public QueryStatistics awaitResult() {
        return result.join();
    }
}
