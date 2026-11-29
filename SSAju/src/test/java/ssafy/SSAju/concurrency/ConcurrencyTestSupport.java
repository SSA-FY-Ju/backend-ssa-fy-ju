package ssafy.SSAju.concurrency;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** 같은 작업을 여러 스레드에서 동시에 시작해 성공 결과와 실패 예외를 모은다. */
final class ConcurrencyTestSupport {

    private static final long FINISH_TIMEOUT_SECONDS = 60;
    private static final long TERMINATION_TIMEOUT_SECONDS = 5;

    private ConcurrencyTestSupport() {
    }

    record Outcome<T>(List<T> successes, List<Throwable> failures) {
    }

    static <T> Outcome<T> runConcurrently(int threadCount, Callable<T> task) throws InterruptedException {
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        List<T> successes = new CopyOnWriteArrayList<>();
        List<Throwable> failures = new CopyOnWriteArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    successes.add(task.call());
                } catch (Throwable e) {
                    failures.add(e);
                } finally {
                    doneLatch.countDown();
                }
            });
        }
        startLatch.countDown();
        try {
            if (!doneLatch.await(FINISH_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                throw new IllegalStateException("동시 실행이 제한 시간 안에 끝나지 않았습니다.");
            }
        } finally {
            executor.shutdown();
            if (!executor.awaitTermination(TERMINATION_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        }
        return new Outcome<>(List.copyOf(successes), List.copyOf(failures));
    }
}
