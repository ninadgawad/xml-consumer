package io.github.ninadgawad.xmlconsumer.cli;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.ninadgawad.xmlconsumer.Fixtures;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class MainTest {

  @TempDir Path temp;

  private final ByteArrayOutputStream out = new ByteArrayOutputStream();
  private final ByteArrayOutputStream err = new ByteArrayOutputStream();

  private int run(String... args) {
    var stdout = new PrintStream(out, true, UTF_8);
    return Main.run(args, stdout, stdout, new PrintStream(err, true, UTF_8), null);
  }

  private String fixture(String name) throws IOException {
    Path file = temp.resolve(name);
    try (var in = Fixtures.open(name)) {
      Files.copy(in, file);
    }
    return file.toString();
  }

  @ParameterizedTest
  @CsvSource({
    "medicine, label.xml, DUVYZAT",
    "alerts, alerts.xml, Example Event",
    "quakes, quakes.xml, quarry blast",
    "metar, metar.xml, PANC"
  })
  void readsASavedFileInEveryFormat(String command, String file, String expected)
      throws IOException {
    String path = fixture(file);

    for (String format : new String[] {"table", "csv", "json"}) {
      out.reset();
      assertThat(run(command, "--file", path, "--format", format)).isZero();
      assertThat(out.toString(UTF_8)).contains(expected);
    }
  }

  @Test
  void filtersAlertsAndQuakes() throws IOException {
    assertThat(run("alerts", "--file", fixture("alerts.xml"), "--severity", "extreme")).isZero();
    assertThat(run("quakes", "--file", fixture("quakes.xml"), "--min-magnitude", "9.9")).isZero();

    assertThat(out.toString(UTF_8)).contains("(no results)").doesNotContain("Example Event");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "nonsense",
        "medicine",
        "medicine --setid not-a-uuid",
        "medicine --name x --file y",
        "metar",
        "metar --station K",
        "metar --station KJFK --hours 0",
        "alerts --area California",
        "alerts --severity huge",
        "quakes --window year",
        "quakes --min-magnitude big",
        "quakes --top",
        "quakes --top 1 --top 2",
        "quakes extra",
        "all --file x"
      })
  void reportsUsageErrors(String line) {
    assertThat(run(line.isEmpty() ? new String[0] : line.split(" "))).isEqualTo(Main.USAGE);
    assertThat(err.toString(UTF_8)).contains("Usage:");
  }

  @Test
  void mapsFailuresToExitCodesWithoutStackTraces() throws IOException {
    assertThat(run("metar", "--file", temp.resolve("absent.xml").toString())).isEqualTo(Main.FETCH);

    Path bad = Files.writeString(temp.resolve("bad.xml"), "<oops>");
    assertThat(run("metar", "--file", bad.toString())).isEqualTo(Main.PARSE);
    assertThat(err.toString(UTF_8)).doesNotContain("\tat ");

    assertThat(run("metar", "--file", bad.toString(), "--verbose")).isEqualTo(Main.PARSE);
    assertThat(err.toString(UTF_8)).contains("\tat ");
  }

  @Test
  void printsHelpAndVersion() {
    assertThat(run("help")).isZero();
    assertThat(run("version")).isZero();

    assertThat(out.toString(UTF_8)).contains("Exit codes").contains("xml-consumer ");
  }

  @ParameterizedTest
  @ValueSource(strings = {"dom", "stax"})
  void benchmarkWorkerReportsEventsTimeAndHeap(String mode) throws IOException {
    assertThat(run("bench-worker", "--mode", mode, "--file", fixture("quakes.xml"))).isZero();
    assertThat(out.toString(UTF_8).strip()).matches("4 \\d+ \\d+");
  }
}
