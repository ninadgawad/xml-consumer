package io.github.ninadgawad.xmlconsumer.cli;

import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.function.Consumer;

/** Keeps the first {@code limit} items of a stream in a given order, using bounded memory. */
final class TopN<T> implements Consumer<T> {

  private final int limit;
  private final Comparator<? super T> order;
  private final PriorityQueue<T> worstFirst;

  TopN(int limit, Comparator<? super T> order) {
    this.limit = limit;
    this.order = order;
    this.worstFirst = new PriorityQueue<>(order.reversed());
  }

  @Override
  public void accept(T item) {
    worstFirst.add(item);
    if (worstFirst.size() > limit) {
      worstFirst.remove();
    }
  }

  List<T> sorted() {
    return worstFirst.stream().sorted(order).toList();
  }
}
