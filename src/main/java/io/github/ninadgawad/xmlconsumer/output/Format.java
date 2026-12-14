package io.github.ninadgawad.xmlconsumer.output;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.SequencedMap;
import java.util.stream.Collectors;

/** The output formats of the command line. */
public enum Format {
  TABLE,
  CSV,
  JSON;

  private static final int MAX_CELL = 60;

  /**
   * Renders rows that all share the same columns. {@code json} is what the JSON format writes,
   * which may be richer than the flat rows.
   */
  public String render(List<? extends SequencedMap<String, ?>> rows, Object json) {
    return switch (this) {
      case JSON -> JsonWriter.write(json);
      case CSV -> csv(rows);
      case TABLE -> table(rows);
    };
  }

  private static String csv(List<? extends SequencedMap<String, ?>> rows) {
    if (rows.isEmpty()) {
      return "";
    }
    var lines = new ArrayList<String>();
    lines.add(csvLine(rows.getFirst().sequencedKeySet()));
    rows.forEach(row -> lines.add(csvLine(row.sequencedValues())));
    return String.join("\n", lines);
  }

  private static String csvLine(Collection<?> values) {
    return values.stream().map(Format::csvCell).collect(Collectors.joining(","));
  }

  private static String csvCell(Object value) {
    String text = text(value);
    // Spreadsheets execute cells that look like formulas, and this text comes from outside.
    if (!isNumber(value) && !text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
      text = "'" + text;
    }
    return text.matches("(?s).*[\",\r\n].*") ? '"' + text.replace("\"", "\"\"") + '"' : text;
  }

  private static boolean isNumber(Object value) {
    return value instanceof Number
        || value instanceof Optional<?> o && o.orElse(null) instanceof Number;
  }

  private static String table(List<? extends SequencedMap<String, ?>> rows) {
    if (rows.isEmpty()) {
      return "(no results)";
    }
    var header = List.copyOf(rows.getFirst().sequencedKeySet());
    List<List<String>> cells =
        rows.stream()
            .map(row -> row.sequencedValues().stream().map(Format::cell).toList())
            .toList();
    int[] widths = new int[header.size()];
    for (int column = 0; column < widths.length; column++) {
      int c = column;
      widths[c] =
          Math.max(
              header.get(c).length(),
              cells.stream().mapToInt(row -> row.get(c).length()).max().orElse(0));
    }
    var lines = new ArrayList<String>();
    lines.add(tableLine(header, widths));
    lines.add(tableLine(Arrays.stream(widths).mapToObj("-"::repeat).toList(), widths));
    cells.forEach(row -> lines.add(tableLine(row, widths)));
    return String.join("\n", lines);
  }

  private static String tableLine(List<String> cells, int[] widths) {
    var line = new StringBuilder();
    for (int i = 0; i < widths.length; i++) {
      line.append(cells.get(i)).append(" ".repeat(widths[i] - cells.get(i).length() + 2));
    }
    return line.toString().stripTrailing();
  }

  private static String cell(Object value) {
    String text = printable(text(value));
    return text.length() > MAX_CELL ? text.substring(0, MAX_CELL - 3) + "..." : text;
  }

  /** Removes control characters, so remote text cannot send escape sequences to a terminal. */
  public static String printable(String text) {
    return text.replaceAll("\\p{Cc}+", " ");
  }

  private static String text(Object value) {
    return switch (value) {
      case null -> "";
      case Optional<?> optional -> text(optional.orElse(null));
      case Collection<?> items ->
          items.stream().map(Format::text).collect(Collectors.joining("; "));
      default -> value.toString();
    };
  }
}
