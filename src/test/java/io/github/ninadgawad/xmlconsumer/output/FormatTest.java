package io.github.ninadgawad.xmlconsumer.output;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SequencedMap;
import org.junit.jupiter.api.Test;

class FormatTest {

  private static SequencedMap<String, Object> row(Object name, Object value) {
    var row = new LinkedHashMap<String, Object>();
    row.put("name", name);
    row.put("value", value);
    return row;
  }

  @Test
  void writesJsonWithEscapes() {
    var value = new LinkedHashMap<String, Object>();
    value.put("text", "a\"b\\c\nd\u00e9\u001b");
    value.put("list", List.of(1, true, Optional.empty(), Double.NaN));
    value.put("empty", Map.of());
    value.put("none", List.of());

    assertThat(JsonWriter.write(value))
        .contains("\"a\\\"b\\\\c\\nd\\u00e9\\u001b\"")
        .contains("1,\n    true,\n    null,\n    null")
        .contains("\"empty\": {}")
        .contains("\"none\": []");
  }

  @Test
  void quotesCsvAndDefusesFormulas() {
    var csv =
        Format.CSV.render(
            List.of(row("=1+1", -5), row("a,\"b\"", Optional.of(-1.5)), row("@x", "-x")), null);

    assertThat(csv).isEqualTo("name,value\n'=1+1,-5\n\"a,\"\"b\"\"\",-1.5\n'@x,'-x");
  }

  @Test
  void alignsTablesAndStripsControlCharacters() {
    var table =
        Format.TABLE.render(
            List.of(row("\u001b[31mred", Optional.empty()), row("x".repeat(80), List.of(1, 2))),
            null);

    assertThat(table.lines().toList())
        .hasSize(4)
        .allSatisfy(line -> assertThat(line.length()).isLessThanOrEqualTo(68));
    assertThat(table).doesNotContain("\u001b").contains("1; 2").contains("...");
  }

  @Test
  void saysWhenThereIsNothing() {
    assertThat(Format.TABLE.render(List.of(), null)).isEqualTo("(no results)");
    assertThat(Format.CSV.render(List.of(), null)).isEmpty();
    assertThat(Format.JSON.render(List.of(), List.of())).isEqualTo("[]");
  }
}
