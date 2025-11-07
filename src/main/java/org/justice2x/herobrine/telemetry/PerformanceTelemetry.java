package org.justice2x.herobrine.telemetry;

import net.minecraft.util.Identifier;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.DoubleAdder;
import java.util.concurrent.atomic.LongAdder;
import java.util.stream.Collectors;

/**
 * Lightweight telemetry sink captured for `/echoes perf dump` and CI profiling gates.
 */
public final class PerformanceTelemetry {

    private final LongAdder encounterCount = new LongAdder();
    private final LongAdder encounterSuccess = new LongAdder();
    private final LongAdder totalEncounterNanos = new LongAdder();
    private final AtomicLong maxEncounterNanos = new AtomicLong();

    private final LongAdder suspicionEvents = new LongAdder();
    private final DoubleAdder suspicionDeltaTotal = new DoubleAdder();

    private final Map<String, ModuleMetric> moduleMetrics = new ConcurrentHashMap<>();
    private final Map<String, LongAdder> claimBlocks = new ConcurrentHashMap<>();
    private final long startNanos = System.nanoTime();

    public void recordEncounter(Identifier id, long durationNanos, boolean executed) {
        encounterCount.increment();
        totalEncounterNanos.add(durationNanos);
        maxEncounterNanos.accumulateAndGet(durationNanos, Math::max);
        if (executed) {
            encounterSuccess.increment();
        }
        moduleMetrics.computeIfAbsent(id.toString(), ModuleMetric::new).record(durationNanos, executed);
    }

    public void recordSuspicion(double delta) {
        if (Math.abs(delta) < 1.0e-4) {
            return;
        }
        suspicionEvents.increment();
        suspicionDeltaTotal.add(delta);
    }

    public void recordClaimBlock(String source) {
        claimBlocks.computeIfAbsent(source, key -> new LongAdder()).increment();
    }

    public PerfSnapshot snapshot() {
        long totalEncounters = encounterCount.sum();
        double avgEncounterMicros = totalEncounters == 0
                ? 0.0
                : (totalEncounterNanos.sum() / 1000.0) / totalEncounters;
        long maxMicros = maxEncounterNanos.get() / 1000;
        double successRate = totalEncounters == 0
                ? 0.0
                : (encounterSuccess.sum() * 100.0) / totalEncounters;

        long suspicionCount = suspicionEvents.sum();
        double avgSuspicionDelta = suspicionCount == 0 ? 0.0 : suspicionDeltaTotal.sum() / suspicionCount;
        long uptimeSeconds = Math.max(1, (System.nanoTime() - startNanos) / 1_000_000_000L);
        double suspicionPerMinute = (suspicionCount * 60.0) / uptimeSeconds;

        List<ModuleSample> heavyModules = moduleMetrics.values().stream()
                .map(ModuleMetric::snapshot)
                .filter(sample -> sample.executions() > 0)
                .sorted(Comparator.comparingDouble(ModuleSample::avgMicros).reversed())
                .limit(5)
                .toList();

        Map<String, Long> claimSnapshot = claimBlocks.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().sum()));

        return new PerfSnapshot(
                totalEncounters,
                successRate,
                avgEncounterMicros,
                maxMicros,
                heavyModules,
                suspicionCount,
                suspicionPerMinute,
                avgSuspicionDelta,
                claimSnapshot
        );
    }

    private static final class ModuleMetric {
        private final String id;
        private final LongAdder executions = new LongAdder();
        private final LongAdder totalNanos = new LongAdder();
        private final AtomicLong maxNanos = new AtomicLong();

        private ModuleMetric(String id) {
            this.id = id;
        }

        void record(long nanos, boolean executed) {
            if (!executed) {
                return;
            }
            executions.increment();
            totalNanos.add(nanos);
            maxNanos.accumulateAndGet(nanos, Math::max);
        }

        ModuleSample snapshot() {
            long count = executions.sum();
            double avgMicros = count == 0 ? 0.0 : (totalNanos.sum() / 1000.0) / count;
            long maxMicros = maxNanos.get() / 1000;
            return new ModuleSample(id, count, avgMicros, maxMicros);
        }
    }

    public record ModuleSample(String moduleId, long executions, double avgMicros, long maxMicros) {
    }

    public record PerfSnapshot(long encounterCount,
                               double encounterSuccessRate,
                               double avgEncounterMicros,
                               long maxEncounterMicros,
                               List<ModuleSample> heavyModules,
                               long suspicionEvents,
                               double suspicionPerMinute,
                               double averageSuspicionDelta,
                               Map<String, Long> claimBlocks) {
    }
}
