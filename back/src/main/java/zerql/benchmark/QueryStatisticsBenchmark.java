package zerql.benchmark;

import java.util.List;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;
import zerql.Query;
import zerql.QueryGenerator;
import zerql.QueryStatistics;
import zerql.QueryStatisticsCalculator;
import zerql.ReactiveQueryStatisticsCalculator;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Warmup(iterations = 2, time = 500, timeUnit = TimeUnit.MILLISECONDS)
@Measurement(iterations = 3, time = 500, timeUnit = TimeUnit.MILLISECONDS)
@Fork(1)
@State(Scope.Benchmark)
public class QueryStatisticsBenchmark {
    @Param("5000")
    public int elementCount;

    @Param("0")
    public long delayNanos;

    private List<Query> queries;

    @Setup(Level.Trial)
    public void setUp() {
        queries = QueryGenerator.generate(elementCount, elementCount);
    }

    @Benchmark
    public QueryStatistics sequentialStream() {
        return QueryStatisticsCalculator.standardStream(queries, delayNanos);
    }

    @Benchmark
    public QueryStatistics parallelStream() {
        return QueryStatisticsCalculator.parallelStream(queries, delayNanos);
    }

    @Benchmark
    public QueryStatistics customForkJoinPool() {
        return QueryStatisticsCalculator.customPoolStream(queries, delayNanos);
    }

    @Benchmark
    public QueryStatistics reactiveObservable() {
        return ReactiveQueryStatisticsCalculator.observable(queries, delayNanos).blockingGet();
    }
}
