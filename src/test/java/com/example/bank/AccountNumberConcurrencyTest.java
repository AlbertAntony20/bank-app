
package com.example.bank;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;

class AccountNumberConcurrencyTest {

    @Test
    void shouldGenerateUniqueAccountNumbersConcurrently()
            throws Exception {

        int threadCount = 16;
        int accountsPerThread = 100;

        ExecutorService executor =
                Executors.newFixedThreadPool(threadCount);

        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch start = new CountDownLatch(1);

        try {
            List<Future<List<String>>> futures = new ArrayList<>();

            Customer customer = new Customer(
                    "CONCURRENCY-TEST",
                    "Concurrency Test",
                    "concurrency@example.com");

            for (int i = 0; i < threadCount; i++) {

                Future<List<String>> future = executor.submit(() -> {

                    List<String> accountNumbers = new ArrayList<>();

                    ready.countDown();
                    start.await();

                    for (int j = 0; j < accountsPerThread; j++) {

                        SavingsAccount account =
                                new SavingsAccount(customer, 1000.0);

                        accountNumbers.add(account.getAccountNumber());
                    }

                    return accountNumbers;
                });

                futures.add(future);
            }

            ready.await();
            start.countDown();

            Set<String> uniqueAccountNumbers = new HashSet<>();

            for (Future<List<String>> future : futures) {
                uniqueAccountNumbers.addAll(future.get());
            }

            int expectedCount = threadCount * accountsPerThread;

            assertEquals(expectedCount, uniqueAccountNumbers.size(),
                    "Concurrent account creation generated duplicate numbers");

            assertTrue(uniqueAccountNumbers.stream()
                    .allMatch(number -> number.matches("ACC\\d+")),
                    "Every account number must follow the ACC format");

        } finally {
            executor.shutdownNow();
        }
    }
}
