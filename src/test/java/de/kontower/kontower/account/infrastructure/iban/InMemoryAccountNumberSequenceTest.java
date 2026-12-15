package de.kontower.kontower.account.infrastructure.iban;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

class InMemoryAccountNumberSequenceTest {

    @Test
    void startsAtOneByDefault() {
        assertThat(new InMemoryAccountNumberSequence().nextValue()).isEqualTo(1);
    }

    @Test
    void returnsIncreasingValuesWithoutGaps() {
        InMemoryAccountNumberSequence sequence = new InMemoryAccountNumberSequence();

        assertThat(List.of(sequence.nextValue(), sequence.nextValue(), sequence.nextValue()))
                .containsExactly(1L, 2L, 3L);
    }

    @Test
    void canStartAtGivenValue() {
        assertThat(new InMemoryAccountNumberSequence(500).nextValue()).isEqualTo(500);
    }

    @Test
    void rejectsFirstValueBelowOne() {
        assertThatThrownBy(() -> new InMemoryAccountNumberSequence(0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void concurrentCallsNeverReturnTheSameValue() throws Exception {
        int threads = 8;
        int callsPerThread = 2_000;
        InMemoryAccountNumberSequence sequence = new InMemoryAccountNumberSequence();
        Set<Long> values = ConcurrentHashMap.newKeySet();
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(threads);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    for (int i = 0; i < callsPerThread; i++) {
                        values.add(sequence.nextValue());
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get();
            }
        } finally {
            executor.shutdownNow();
        }

        int total = threads * callsPerThread;
        assertThat(values).hasSize(total);
        assertThat(values).containsExactlyInAnyOrderElementsOf(LongStream.rangeClosed(1, total).boxed().toList());
    }
}
