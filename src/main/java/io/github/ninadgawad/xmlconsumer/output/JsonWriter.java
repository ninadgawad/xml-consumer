package io.github.ninadgawad.xmlconsumer.output;

import java.util.Iterator;
import java.util.Map;
import java.util.Optional;

/**
 * A minimal JSON serialiser for maps, iterables, strings, numbers and booleans.
 *
 * <p>Empty optionals become {@code null}; any other object is written as its string form. Non-ASCII
 * characters are escaped, so the output survives any console encoding.
 */
public final class JsonWriter {

  private final StringBuilder out = new StringBuilder();

  private JsonWriter() {}

  /** Serialises a value with two-space indentation. */
  public static String write(Object value) {
    var writer = new JsonWriter();
    writer.value(value, 0);
    return writer.out.toString();
  }

  private void value(Object value, int depth) {
    switch (value) {
      case null -> out.append("null");
      case Optional<?> optional -> value(optional.orElse(null), depth);
      case Boolean b -> out.append(b.booleanValue());
      case Double d when !Double.isFinite(d) -> out.append("null");
      case Number n -> out.append(n);
      case Map<?, ?> map -> object(map, depth);
      case Iterable<?> items -> array(items.iterator(), depth);
      default -> string(value.toString());
    }
  }

  private void object(Map<?, ?> map, int depth) {
    out.append('{');
    var separator = "";
    for (var entry : map.entrySet()) {
      out.append(separator);
      newline(depth + 1);
      string(String.valueOf(entry.getKey()));
      out.append(": ");
      value(entry.getValue(), depth + 1);
      separator = ",";
    }
    if (!map.isEmpty()) {
      newline(depth);
    }
    out.append('}');
  }

  private void array(Iterator<?> items, int depth) {
    out.append('[');
    boolean empty = !items.hasNext();
    while (items.hasNext()) {
      newline(depth + 1);
      value(items.next(), depth + 1);
      if (items.hasNext()) {
        out.append(',');
      }
    }
    if (!empty) {
      newline(depth);
    }
    out.append(']');
  }

  private void newline(int depth) {
    out.append('\n').append("  ".repeat(depth));
  }

  private void string(String text) {
    out.append('"');
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      switch (c) {
        case '"' -> out.append("\\\"");
        case '\\' -> out.append("\\\\");
        case '\n' -> out.append("\\n");
        case '\r' -> out.append("\\r");
        case '\t' -> out.append("\\t");
        default -> {
          if (c < 0x20 || c > 0x7e) {
            out.append("\\u%04x".formatted((int) c));
          } else {
            out.append(c);
          }
        }
      }
    }
    out.append('"');
  }
}
