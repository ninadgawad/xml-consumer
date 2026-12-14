package io.github.ninadgawad.xmlconsumer.cli;

import io.github.ninadgawad.xmlconsumer.FeedFetchException;
import io.github.ninadgawad.xmlconsumer.FeedParseException;
import io.github.ninadgawad.xmlconsumer.FeedValidationException;
import io.github.ninadgawad.xmlconsumer.XmlConsumerException;
import io.github.ninadgawad.xmlconsumer.http.TokenBucket;
import io.github.ninadgawad.xmlconsumer.http.XmlSource;
import io.github.ninadgawad.xmlconsumer.output.Format;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

/** Entry point of the command line. */
public final class Main {

  static final int OK = 0;
  static final int USAGE = 1;
  static final int FETCH = 2;
  static final int PARSE = 3;

  private static final String HELP =
      """
      Usage: xml-consumer <command> [options]

      Commands:
        medicine --name <medicine> | --setid <uuid> | --file <label.xml>   [--top n]
        alerts   [--area CA] [--severity extreme|severe|moderate|minor] [--top n] [--file f]
        quakes   [--window hour|day|week|month] [--min-magnitude m] [--validate] [--top n]
                 [--file f]
        metar    --station KJFK,KSFO [--hours n] | --file <metar.xml>
        all      fetch every feed at once and print a summary
        bench    [--file f]   compare DOM and StAX on a month of earthquakes
        help, version

      Options for every command:
        --format table|csv|json   output format (default table)
        --no-cache                always download, ignore ~/.cache/xml-consumer
        --verbose                 print stack traces on failure

      Environment:
        XML_CONSUMER_CONTACT      optional contact added to the User-Agent, for example
                                  "Jane Doe jane@example.com"

      Exit codes: 0 ok, 1 usage error, 2 network or feed error, 3 parse or validation error
      """;

  private Main() {}

  public static void main(String[] args) {
    // CSV and JSON are for other programs, so they are UTF-8 whatever the console uses.
    var utf8 =
        new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
    int code = run(args, System.out, utf8, System.err, System.getenv("XML_CONSUMER_CONTACT"));
    utf8.flush();
    System.exit(code);
  }

  static int run(
      String[] args, PrintStream text, PrintStream data, PrintStream err, String contact) {
    Command command;
    try {
      command = ArgumentParser.parse(args);
    } catch (UsageException e) {
      err.println("Error: " + Format.printable(e.getMessage()));
      err.println();
      err.print(HELP);
      return USAGE;
    }
    var out = command.common().format() == Format.TABLE ? text : data;
    try {
      return execute(command, out, err, contact);
    } catch (XmlConsumerException e) {
      report(e.getMessage(), e, command.common(), err);
      return exitCode(e);
    } catch (RuntimeException e) {
      report("Unexpected error: " + e, e, command.common(), err);
      return PARSE;
    }
  }

  private static int execute(Command command, PrintStream out, PrintStream err, String contact) {
    return switch (command) {
      case Command.Help ignored -> {
        out.print(HELP);
        yield OK;
      }
      case Command.Version ignored -> {
        out.println("xml-consumer " + version());
        yield OK;
      }
      case Command.BenchWorker(var mode, var file, var common) -> {
        Benchmark.work(mode, file, out);
        yield OK;
      }
      default -> {
        try (var source = source(command.common(), contact)) {
          yield runFeed(command, new Runner(source, out, err), out);
        }
      }
    };
  }

  private static int runFeed(Command command, Runner runner, PrintStream out) {
    switch (command) {
      case Command.Medicine medicine -> runner.medicine(medicine);
      case Command.Alerts alerts -> runner.alerts(alerts);
      case Command.Quakes quakes -> runner.quakes(quakes);
      case Command.Metars metars -> runner.metar(metars);
      case Command.All all -> {
        return runner.all(all);
      }
      case Command.Bench(var file, var common) -> bench(runner, file, out);
      case Command.Help ignored -> throw new IllegalStateException("handled earlier");
      case Command.Version ignored -> throw new IllegalStateException("handled earlier");
      case Command.BenchWorker ignored -> throw new IllegalStateException("handled earlier");
    }
    return OK;
  }

  private static void bench(Runner runner, Optional<Path> file, PrintStream out) {
    if (file.isPresent()) {
      Benchmark.run(file.get(), out);
      return;
    }
    try {
      Path download = Files.createTempFile("xml-consumer-bench", ".quakeml");
      try (var in = runner.open(file, Endpoints.quakes(Command.Window.MONTH))) {
        Files.copy(in, download, StandardCopyOption.REPLACE_EXISTING);
        Benchmark.run(download, out);
      } finally {
        Files.deleteIfExists(download);
      }
    } catch (IOException e) {
      throw new FeedFetchException("Could not save the benchmark input: " + e.getMessage(), e);
    }
  }

  private static XmlSource source(Command.Common common, String contact) {
    String agent =
        "xml-consumer/" + version() + " (+https://github.io/github/ninadgawad/xml-consumer)";
    if (contact != null && !contact.isBlank()) {
      agent += " " + contact.replaceAll("[^\\x20-\\x7e]", "").strip();
    }
    return new XmlSource(
        new XmlSource.Options(
            agent,
            common.noCache() ? Optional.empty() : Optional.of(XmlSource.defaultCacheDirectory()),
            Duration.ofMinutes(3),
            // Aviation Weather allows 100 requests a minute, the strictest published limit.
            new TokenBucket(5, 1.5),
            Clock.systemUTC()));
  }

  private static String version() {
    return Objects.requireNonNullElse(Main.class.getPackage().getImplementationVersion(), "dev");
  }

  static int exitCode(XmlConsumerException e) {
    return switch (e) {
      case FeedFetchException ignored -> FETCH;
      case FeedParseException ignored -> PARSE;
      case FeedValidationException ignored -> PARSE;
    };
  }

  static void report(String message, Exception e, Command.Common common, PrintStream err) {
    err.println("Error: " + Format.printable(message));
    if (common.verbose()) {
      e.printStackTrace(err);
    }
  }
}
