package de.kontower.kontower.account.infrastructure.iban;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.kontower.kontower.account.domain.Iban;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

class KontoWerkIbanGeneratorTest {

    /** Fictional KontoWerk configuration, not a real bank code. */
    private static final String BANK_CODE = "10020030";
    private static final BankNumberingPolicy POLICY = new BankNumberingPolicy(BANK_CODE, "001");

    private static KontoWerkIbanGenerator generatorStartingAt(long firstSerial) {
        return new KontoWerkIbanGenerator(new InMemoryAccountNumberSequence(firstSerial), POLICY);
    }

    @Test
    void generatesExpectedFirstIbans() {
        KontoWerkIbanGenerator generator = generatorStartingAt(1);

        assertThat(generator.generate()).isEqualTo(Iban.of("DE66100200300010000001"));
        assertThat(generator.generate()).isEqualTo(Iban.of("DE39100200300010000002"));
    }

    @Test
    void generatedIbanHasGermanStructureWithBankCodeAndAccountNumber() {
        String iban = generatorStartingAt(1).generate().value();

        assertThat(iban).hasSize(22).startsWith("DE");
        assertThat(iban.substring(4, 12)).isEqualTo(BANK_CODE);
        assertThat(iban.substring(12)).isEqualTo("0010000001");
    }

    @Test
    void generatedIbanHasValidMod97CheckDigits() {
        Iban iban = generatorStartingAt(1).generate();

        String expectedCheckDigits = GermanIbanCalculator.checkDigits(iban.value().substring(4));
        assertThat(iban.value().substring(2, 4)).isEqualTo(expectedCheckDigits);
        // Iban's constructor re-validates the MOD-97 checksum.
        assertThat(Iban.of(iban.value())).isEqualTo(iban);
    }

    @Test
    void accountNumbersInGeneratedIbansIncreaseSequentially() {
        KontoWerkIbanGenerator generator = generatorStartingAt(1);

        List<String> accountNumbers = List.of(
                generator.generate().value().substring(12),
                generator.generate().value().substring(12),
                generator.generate().value().substring(12));

        assertThat(accountNumbers).containsExactly("0010000001", "0010000002", "0010000003");
    }

    @Test
    void manyGeneratedIbansAreUnique() {
        KontoWerkIbanGenerator generator = generatorStartingAt(1);
        Set<Iban> ibans = new HashSet<>();

        for (int i = 0; i < 10_000; i++) {
            ibans.add(generator.generate());
        }

        assertThat(ibans).hasSize(10_000);
    }

    @Test
    void generationIsDeterministicNotRandom() {
        KontoWerkIbanGenerator first = generatorStartingAt(1);
        KontoWerkIbanGenerator second = generatorStartingAt(1);

        for (int i = 0; i < 100; i++) {
            assertThat(first.generate()).isEqualTo(second.generate());
        }
    }

    @Test
    void concurrentGenerationProducesUniqueIbans() throws Exception {
        int threads = 8;
        int callsPerThread = 1_000;
        KontoWerkIbanGenerator generator = generatorStartingAt(1);
        Set<Iban> ibans = ConcurrentHashMap.newKeySet();
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(threads);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    for (int i = 0; i < callsPerThread; i++) {
                        ibans.add(generator.generate());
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

        assertThat(ibans).hasSize(threads * callsPerThread);
    }

    @Test
    void failsSafelyWhenBranchNumberRangeIsExhausted() {
        KontoWerkIbanGenerator generator = generatorStartingAt(BankNumberingPolicy.MAX_SERIAL);

        assertThat(generator.generate().value()).endsWith("0019999999");
        assertThatThrownBy(generator::generate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("exhausted");
        // keeps failing instead of wrapping around to already used numbers
        assertThatThrownBy(generator::generate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsMissingDependencies() {
        assertThatThrownBy(() -> new KontoWerkIbanGenerator(null, POLICY)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new KontoWerkIbanGenerator(new InMemoryAccountNumberSequence(), null))
                .isInstanceOf(NullPointerException.class);
    }
}
