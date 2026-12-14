package zerql.benchmark;

import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;
import zerql.QueryStatistics;
import zerql.ReactiveQueryStatisticsCalculator;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Warmup(iterations = 3, time = 1, timeUnit = TimeUnit.SECONDS)
@Measurement(iterations = 5, time = 1, timeUnit = TimeUnit.SECONDS)
@Fork(1)
@State(Scope.Benchmark)
public class FlowableBackpressureBenchmark {
    @Param({"100001", "250000"})
    public int elementCount;

    @Param("256")
    public int requestBatchSize;

    @Benchmark
    public QueryStatistics flowableWithBackpressure() {
        return ReactiveQueryStatisticsCalculator.flowable(
                elementCount,
                elementCount,
                requestBatchSize);
    }
}
