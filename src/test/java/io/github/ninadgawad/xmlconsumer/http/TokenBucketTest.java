package io.github.ninadgawad.xmlconsumer.http;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class TokenBucketTest {

  private final AtomicLong now = new AtomicLong();
  private Duration slept = Duration.ZERO;

  private TokenBucket bucket(int capacity, double perSecond) {
    return new TokenBucket(
        capacity,
        perSecond,
        now::get,
        duration -> {
          slept = slept.plus(duration);
          now.addAndGet(duration.toNanos());
        });
  }

  @Test
  void allowsABurstUpToCapacityWithoutWaiting() throws InterruptedException {
    var bucket = bucket(3, 10);
    for (int i = 0; i < 3; i++) {
      bucket.acquire();
    }

    assertThat(slept).isZero();
  }

  @Test
  void holdsTheSustainedRateAfterTheBurst() throws InterruptedException {
    var bucket = bucket(1, 10);
    for (int i = 0; i < 11; i++) {
      bucket.acquire();
    }

    assertThat(slept).isBetween(Duration.ofMillis(999), Duration.ofMillis(1001));
  }

  @Test
  void rejectsNonsense() {
    assertThatThrownBy(() -> new TokenBucket(0, 1)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new TokenBucket(1, 0)).isInstanceOf(IllegalArgumentException.class);
  }
}
