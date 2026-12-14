package io.github.ninadgawad.xmlconsumer.cli;

import io.github.ninadgawad.xmlconsumer.alerts.WeatherAlert.Severity;
import io.github.ninadgawad.xmlconsumer.output.Format;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Turns command-line arguments into a {@link Command}. */
final class ArgumentParser {

  private static final Set<String> FLAGS = Set.of("--no-cache", "--verbose", "--validate");
  private static final Pattern SET_ID =
      Pattern.compile("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}");
  private static final Pattern AREA = Pattern.compile("[A-Z]{2}");
  private static final Pattern STATION = Pattern.compile("[A-Z0-9]{4}");
  private static final int DEFAULT_TOP = 20;

  private final Map<String, String> options = new HashMap<>();

  private ArgumentParser() {}

  static Command parse(String... args) {
    if (args.length == 0) {
      throw new UsageException("No command given");
    }
    var parser = new ArgumentParser();
    parser.read(args);
    return parser.command(args[0]);
  }

  private void read(String[] args) {
    for (int i = 1; i < args.length; i++) {
      String name = args[i];
      if (!name.startsWith("--")) {
        throw new UsageException("Unexpected argument: " + name);
      }
      String value = "";
      if (!FLAGS.contains(name)) {
        if (i + 1 >= args.length || args[i + 1].startsWith("--")) {
          throw new UsageException(name + " needs a value");
        }
        value = args[++i];
      }
      if (options.put(name, value) != null) {
        throw new UsageException(name + " was given twice");
      }
    }
  }

  private Command command(String name) {
    var common =
        new Command.Common(
            take("--format").map(v -> constant(Format.class, "--format", v)).orElse(Format.TABLE),
            take("--no-cache").isPresent(),
            take("--verbose").isPresent());
    Command command =
        switch (name) {
          case "medicine" -> medicine(common);
          case "alerts" ->
              new Command.Alerts(
                  take("--area").map(v -> matching(AREA, "--area", v.toUpperCase(Locale.ROOT))),
                  take("--severity").map(v -> constant(Severity.class, "--severity", v)),
                  top(),
                  file(),
                  common);
          case "quakes" ->
              new Command.Quakes(
                  take("--window")
                      .map(v -> constant(Command.Window.class, "--window", v))
                      .orElse(Command.Window.DAY),
                  take("--min-magnitude").map(ArgumentParser::magnitude),
                  top(),
                  take("--validate").isPresent(),
                  file(),
                  common);
          case "metar" -> metar(common);
          case "all" -> new Command.All(common);
          case "bench" -> new Command.Bench(file(), common);
          case "bench-worker" ->
              new Command.BenchWorker(
                  constant(Benchmark.Mode.class, "--mode", take("--mode").orElse("")),
                  file().orElseThrow(() -> new UsageException("bench-worker needs --file")),
                  common);
          case "help", "--help", "-h" -> new Command.Help(common);
          case "version", "--version" -> new Command.Version(common);
          default -> throw new UsageException("Unknown command: " + name);
        };
    if (!options.isEmpty()) {
      throw new UsageException(
          "Unknown option for " + name + ": " + String.join(", ", options.keySet()));
    }
    return command;
  }

  private Command medicine(Command.Common common) {
    var medicine =
        new Command.Medicine(
            take("--name"),
            take("--setid").map(v -> matching(SET_ID, "--setid", v)),
            file(),
            top(),
            common);
    long sources =
        Stream.of(medicine.name(), medicine.setId(), medicine.file())
            .filter(Optional::isPresent)
            .count();
    if (sources != 1) {
      throw new UsageException("medicine needs exactly one of --name, --setid or --file");
    }
    return medicine;
  }

  private Command metar(Command.Common common) {
    List<String> stations =
        take("--station").stream()
            .flatMap(v -> Arrays.stream(v.toUpperCase(Locale.ROOT).split(",")))
            .map(v -> matching(STATION, "--station", v.strip()))
            .toList();
    var hours = take("--hours").map(v -> OptionalInt.of(number("--hours", v, 72)));
    var file = file();
    if (stations.isEmpty() == file.isEmpty()) {
      throw new UsageException("metar needs exactly one of --station or --file");
    }
    return new Command.Metars(stations, hours.orElse(OptionalInt.empty()), file, common);
  }

  private Optional<String> take(String name) {
    return Optional.ofNullable(options.remove(name));
  }

  private Optional<Path> file() {
    return take("--file").map(Path::of);
  }

  private int top() {
    return take("--top").map(v -> number("--top", v, 100_000)).orElse(DEFAULT_TOP);
  }

  private static int number(String option, String value, int maximum) {
    if (value.matches("\\d{1,6}")) {
      int number = Integer.parseInt(value);
      if (number >= 1 && number <= maximum) {
        return number;
      }
    }
    throw new UsageException(option + " must be a number from 1 to " + maximum);
  }

  private static BigDecimal magnitude(String value) {
    if (!value.matches("-?\\d{1,2}(\\.\\d{1,3})?")) {
      throw new UsageException("--min-magnitude must be a number such as 4.5");
    }
    return new BigDecimal(value);
  }

  private static String matching(Pattern pattern, String option, String value) {
    if (!pattern.matcher(value).matches()) {
      throw new UsageException("Invalid value for " + option + ": " + value);
    }
    return value;
  }

  private static <E extends Enum<E>> E constant(Class<E> type, String option, String value) {
    return Arrays.stream(type.getEnumConstants())
        .filter(c -> c.name().equalsIgnoreCase(value))
        .findFirst()
        .orElseThrow(() ->
            new UsageException(
                option
                    + " must be one of "
                    + Arrays.stream(type.getEnumConstants())
                        .map(c -> c.name().toLowerCase(Locale.ROOT))
                        .collect(Collectors.joining(", "))));
  }
}
