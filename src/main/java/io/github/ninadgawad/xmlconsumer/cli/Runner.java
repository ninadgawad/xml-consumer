package io.github.ninadgawad.xmlconsumer.cli;

import static io.github.ninadgawad.xmlconsumer.cli.Views.row;

import io.github.ninadgawad.xmlconsumer.FeedFetchException;
import io.github.ninadgawad.xmlconsumer.FeedParser;
import io.github.ninadgawad.xmlconsumer.XmlConsumerException;
import io.github.ninadgawad.xmlconsumer.alerts.AlertParser;
import io.github.ninadgawad.xmlconsumer.alerts.WeatherAlert;
import io.github.ninadgawad.xmlconsumer.http.XmlSource;
import io.github.ninadgawad.xmlconsumer.label.Label;
import io.github.ninadgawad.xmlconsumer.label.LabelListingParser;
import io.github.ninadgawad.xmlconsumer.label.LabelParser;
import io.github.ninadgawad.xmlconsumer.metar.Metar;
import io.github.ninadgawad.xmlconsumer.metar.MetarParser;
import io.github.ninadgawad.xmlconsumer.output.Format;
import io.github.ninadgawad.xmlconsumer.quakes.Quake;
import io.github.ninadgawad.xmlconsumer.quakes.QuakeParser;
import io.github.ninadgawad.xmlconsumer.quakes.QuakeSchema;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.SequencedMap;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Carries out the commands that read feeds. */
final class Runner {

  private static final List<String> SUMMARY_STATIONS = List.of("KJFK", "KORD", "KDEN", "KSFO");

  private final XmlSource source;
  private final PrintStream out;
  private final PrintStream err;

  Runner(XmlSource source, PrintStream out, PrintStream err) {
    this.source = source;
    this.out = out;
    this.err = err;
  }

  void medicine(Command.Medicine command) {
    Format format = command.common().format();
    if (command.name().isPresent()) {
      var endpoint = Endpoints.medicineSearch(command.name(), command.top());
      var rows =
          collect(new LabelListingParser(), fetch(endpoint)).stream().map(Views::listing).toList();
      print(format, rows, rows);
      return;
    }
    var in =
        command
            .setId()
            .map(id -> fetch(Endpoints.medicineLabel(id)))
            .orElseGet(() -> openFile(command.file().orElseThrow()));
    Label label = collect(new LabelParser(), in).getFirst();
    if (format == Format.TABLE) {
      out.println(Format.printable(label.title()));
      out.println(
          Format.printable(
              "Labeler: %s | set %s | version %d | effective %s"
                  .formatted(
                      label.labeler(),
                      label.setId(),
                      label.version(),
                      label.effectiveDate().map(Object::toString).orElse("unknown"))));
      out.println();
    }
    print(format, Views.ingredients(label), Views.label(label));
  }

  void alerts(Command.Alerts command) {
    var top =
        new TopN<WeatherAlert>(
            command.top(),
            Comparator.comparing(WeatherAlert::severity).thenComparing(WeatherAlert::urgency));
    var minimum = command.minimumSeverity().orElse(WeatherAlert.Severity.UNKNOWN);
    read(
        new AlertParser(),
        open(command.file(), Endpoints.alerts(command.area())),
        alert -> {
          // The enum runs from most to least severe.
          if (alert.severity().compareTo(minimum) <= 0) {
            top.accept(alert);
          }
        });
    var rows = top.sorted().stream().map(Views::alert).toList();
    print(command.common().format(), rows, rows);
  }

  void quakes(Command.Quakes command) {
    var top = new TopN<Quake>(command.top(), strongestFirst());
    Consumer<Quake> filtered =
        quake -> {
          if (command.minimumMagnitude().isEmpty()
              || quake
                  .magnitude()
                  .filter(m -> m.value().compareTo(command.minimumMagnitude().get()) >= 0)
                  .isPresent()) {
            top.accept(quake);
          }
        };
    var in = open(command.file(), Endpoints.quakes(command.window()));
    if (command.validate()) {
      validateThenParse(in, filtered);
    } else {
      read(new QuakeParser(), in, filtered);
    }
    var rows = top.sorted().stream().map(Views::quake).toList();
    print(command.common().format(), rows, rows);
  }

  /** Validates and parses one saved copy, so both steps see the same document. */
  private void validateThenParse(InputStream download, Consumer<Quake> sink) {
    try (download) {
      Path copy = Files.createTempFile("xml-consumer", ".quakeml");
      try {
        Files.copy(download, copy, StandardCopyOption.REPLACE_EXISTING);
        try (var bed = schemaDocument(QuakeSchema.BED_URL);
            var root = schemaDocument(QuakeSchema.ROOT_URL);
            var in = Files.newInputStream(copy)) {
          QuakeSchema.compile(bed, root).validate(in);
        }
        err.println("Valid against the QuakeML 1.2 schema.");
        read(new QuakeParser(), Files.newInputStream(copy), sink);
      } finally {
        Files.deleteIfExists(copy);
      }
    } catch (IOException e) {
      throw new FeedFetchException("Could not validate the document: " + e.getMessage(), e);
    }
  }

  private InputStream schemaDocument(URI uri) {
    return source.open(uri, Duration.ofHours(24));
  }

  void metar(Command.Metars command) {
    var in =
        command
            .file()
            .map(Runner::openFile)
            .orElseGet(() -> fetch(Endpoints.metar(command.stations(), command.hours())));
    var rows = collect(new MetarParser(), in).stream().map(Views::metar).toList();
    print(command.common().format(), rows, rows);
  }

  /** Fetches every feed at once, one virtual thread each. A failed feed does not hide the rest. */
  int all(Command.All command) {
    Map<String, Callable<SequencedMap<String, Object>>> feeds = new LinkedHashMap<>();
    feeds.put("alerts", this::alertSummary);
    feeds.put("quakes", this::quakeSummary);
    feeds.put("metar", this::metarSummary);
    feeds.put("medicine", this::medicineSummary);

    var rows = new ArrayList<SequencedMap<String, Object>>();
    int exitCode = Main.OK;
    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
      var pending =
          feeds.entrySet().stream()
              .map(e -> Map.entry(e.getKey(), executor.submit(e.getValue())))
              .toList();
      for (var feed : pending) {
        try {
          rows.add(feed.getValue().get());
        } catch (ExecutionException e) {
          if (!(e.getCause() instanceof XmlConsumerException cause)) {
            throw new IllegalStateException(e.getCause());
          }
          Main.report(feed.getKey() + ": " + cause.getMessage(), cause, command.common(), err);
          exitCode = Math.max(exitCode, Main.exitCode(cause));
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
          throw new FeedFetchException("Interrupted", e);
        }
      }
    }
    print(command.common().format(), rows, rows);
    return exitCode;
  }

  private SequencedMap<String, Object> alertSummary() {
    var alerts = collect(new AlertParser(), fetch(Endpoints.alerts(Optional.empty())));
    String highlight =
        alerts.stream()
            .collect(
                Collectors.groupingBy(WeatherAlert::severity, TreeMap::new, Collectors.counting()))
            .entrySet()
            .stream()
            .map(e -> e.getKey().name().toLowerCase(Locale.ROOT) + " " + e.getValue())
            .collect(Collectors.joining(", "));
    return row("feed", "alerts", "records", alerts.size(), "highlight", highlight);
  }

  private SequencedMap<String, Object> quakeSummary() {
    var quakes = collect(new QuakeParser(), fetch(Endpoints.quakes(Command.Window.DAY)));
    String highlight =
        quakes.stream()
            .min(strongestFirst())
            .flatMap(q -> q.magnitude().map(m -> "strongest M" + m.value() + " " + q.place()))
            .orElse("");
    return row("feed", "quakes (24h)", "records", quakes.size(), "highlight", highlight);
  }

  private SequencedMap<String, Object> metarSummary() {
    var endpoint = Endpoints.metar(SUMMARY_STATIONS, OptionalInt.empty());
    var reports = collect(new MetarParser(), fetch(endpoint));
    String highlight =
        reports.stream()
            .sorted(Comparator.comparing(Metar::station))
            .map(m -> m.station() + " " + m.flightCategory())
            .collect(Collectors.joining(", "));
    return row("feed", "metar", "records", reports.size(), "highlight", highlight);
  }

  private SequencedMap<String, Object> medicineSummary() {
    var latest =
        collect(new LabelListingParser(), fetch(Endpoints.medicineSearch(Optional.empty(), 5)));
    String highlight = latest.isEmpty() ? "" : "newest: " + latest.getFirst().title();
    return row("feed", "medicine labels", "records", latest.size(), "highlight", highlight);
  }

  private static Comparator<Quake> strongestFirst() {
    Function<Quake, BigDecimal> magnitude =
        q -> q.magnitude().map(Quake.Magnitude::value).orElse(null);
    return Comparator.comparing(magnitude, Comparator.nullsLast(Comparator.reverseOrder()))
        .thenComparing(Quake::time, Comparator.reverseOrder());
  }

  /** Opens a saved file when one was given, and the live feed otherwise. */
  InputStream open(Optional<Path> file, Endpoints.Endpoint endpoint) {
    return file.map(Runner::openFile).orElseGet(() -> fetch(endpoint));
  }

  private InputStream fetch(Endpoints.Endpoint endpoint) {
    return source.open(endpoint.uri(), endpoint.maxAge());
  }

  private static InputStream openFile(Path file) {
    try {
      return Files.newInputStream(file);
    } catch (IOException e) {
      throw new FeedFetchException(
          "Cannot open " + file + " (" + e.getClass().getSimpleName() + ")", e);
    }
  }

  private static <T> void read(FeedParser<T> parser, InputStream in, Consumer<? super T> sink) {
    try (in) {
      parser.parse(in, sink);
    } catch (IOException e) {
      throw new FeedFetchException("Could not close the input: " + e.getMessage(), e);
    }
  }

  private static <T> List<T> collect(FeedParser<T> parser, InputStream in) {
    var items = new ArrayList<T>();
    read(parser, in, items::add);
    return items;
  }

  private void print(Format format, List<? extends SequencedMap<String, ?>> rows, Object json) {
    out.println(format.render(rows, json));
  }
}
