package io.github.ninadgawad.xmlconsumer;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;

/** Loads the trimmed samples of the real feeds. */
public final class Fixtures {

  private Fixtures() {}

  public static InputStream open(String name) {
    InputStream in = Fixtures.class.getResourceAsStream("/fixtures/" + name);
    if (in == null) {
      throw new IllegalArgumentException("No fixture " + name);
    }
    return in;
  }

  public static <T> List<T> parse(FeedParser<T> parser, String name) {
    try (InputStream in = open(name)) {
      return parser.parse(in).toList();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
