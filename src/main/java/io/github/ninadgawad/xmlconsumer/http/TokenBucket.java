package io.github.ninadgawad.xmlconsumer.http;

import java.time.Duration;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.LongSupplier;

/** A thread-safe token-bucket rate limiter. */
public final class TokenBucket {

  /** Waits for a number of nanoseconds. Replaceable so that tests do not need real time. */
  @FunctionalInterface
  interface Sleeper {
    void sleep(Duration duration) throws InterruptedException;
  }

  private final int capacity;
  private final double tokensPerNano;
  private final LongSupplier nanoTime;
  private final Sleeper sleeper;
  private final ReentrantLock lock = new ReentrantLock();

  private double tokens;
  private long lastRefill;

  /**
   * Creates a bucket that starts full.
   *
   * @param capacity the largest burst allowed
   * @param tokensPerSecond the sustained rate
   */
  public TokenBucket(int capacity, double tokensPerSecond) {
    this(capacity, tokensPerSecond, System::nanoTime, Thread::sleep);
  }

  TokenBucket(int capacity, double tokensPerSecond, LongSupplier nanoTime, Sleeper sleeper) {
    if (capacity < 1 || !(tokensPerSecond > 0)) {
      throw new IllegalArgumentException("capacity and rate must be positive");
    }
    this.capacity = capacity;
    this.tokensPerNano = tokensPerSecond / 1e9;
    this.nanoTime = nanoTime;
    this.sleeper = sleeper;
    this.tokens = capacity;
    this.lastRefill = nanoTime.getAsLong();
  }

  /** Takes one token, blocking until one is available. */
  public void acquire() throws InterruptedException {
    // The lock is held while sleeping on purpose: waiting callers queue behind each other.
    lock.lockInterruptibly();
    try {
      refill();
      while (tokens < 1) {
        sleeper.sleep(Duration.ofNanos((long) Math.ceil((1 - tokens) / tokensPerNano)));
        refill();
      }
      tokens -= 1;
    } finally {
      lock.unlock();
    }
  }

  private void refill() {
    long now = nanoTime.getAsLong();
    tokens = Math.min(capacity, tokens + (now - lastRefill) * tokensPerNano);
    lastRefill = now;
  }
}
