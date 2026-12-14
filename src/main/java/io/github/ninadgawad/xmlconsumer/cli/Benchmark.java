package io.github.ninadgawad.xmlconsumer.cli;

import io.github.ninadgawad.xmlconsumer.FeedFetchException;
import io.github.ninadgawad.xmlconsumer.FeedParseException;
import io.github.ninadgawad.xmlconsumer.quakes.QuakeParser;
import io.github.ninadgawad.xmlconsumer.security.XmlSecurity;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryType;
import java.lang.ref.Reference;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.xml.sax.SAXException;

/**
 * Compares loading a whole QuakeML document into a DOM with streaming it.
 *
 * <p>Every measurement runs in a fresh JVM, so one parser's garbage cannot inflate the other's
 * numbers.
 */
final class Benchmark {

  enum Mode {
    DOM,
    STAX
  }

  private static final int RUNS = 3;
  private static final List<Integer> HEAP_STEPS_MB = List.of(16, 32, 64, 128, 256, 512, 1024, 2048);

  private Benchmark() {}

  /** Parses the file once and prints events, milliseconds and peak heap bytes. */
  static void work(Mode mode, Path file, PrintStream out) {
    long start = System.nanoTime();
    var events = new AtomicInteger();
    Object retained;
    try (var in = Files.newInputStream(file)) {
      retained =
          switch (mode) {
            case DOM -> {
              var document = XmlSecurity.documentBuilder().parse(in);
              events.set(
                  document
                      .getElementsByTagNameNS("http://quakeml.org/xmlns/bed/1.2", "event")
                      .getLength());
              yield document;
            }
            case STAX -> {
              new QuakeParser().parse(in, quake -> events.incrementAndGet());
              yield events;
            }
          };
    } catch (IOException e) {
      throw new FeedFetchException("Cannot read " + file + ": " + e.getMessage(), e);
    } catch (SAXException e) {
      throw new FeedParseException("Cannot parse " + file + ": " + e.getMessage(), e);
    }
    long millis = (System.nanoTime() - start) / 1_000_000;
    long peak =
        ManagementFactory.getMemoryPoolMXBeans().stream()
            .filter(pool -> pool.getType() == MemoryType.HEAP)
            .mapToLong(pool -> pool.getPeakUsage().getUsed())
            .sum();
    Reference.reachabilityFence(retained);
    out.println(events.get() + " " + millis + " " + peak);
  }

  /** Runs both modes and prints a table. */
  static void run(Path file, PrintStream out) {
    try {
      out.printf(
          Locale.ROOT,
          "File: %.1f MB; Java %s; %d cold runs per parser, median shown%n%n",
          Files.size(file) / 1e6,
          Runtime.version(),
          RUNS);
    } catch (IOException e) {
      throw new FeedFetchException("Cannot read " + file + ": " + e.getMessage(), e);
    }
    out.println("parser  events  time_ms  peak_heap_mb  smallest_xmx_mb");
    for (Mode mode : Mode.values()) {
      var results =
          IntStream.range(0, RUNS)
              .mapToObj(i ->
                  spawn(mode, file, 2048)
                      .orElseThrow(() -> new FeedParseException(mode + " failed with a 2 GB heap")))
              .toList();
      long millis = results.stream().mapToLong(r -> r[1]).sorted().toArray()[RUNS / 2];
      long peak = results.stream().mapToLong(r -> r[2]).sorted().toArray()[RUNS / 2];
      int smallest =
          HEAP_STEPS_MB.stream()
              .filter(mb -> spawn(mode, file, mb).isPresent())
              .findFirst()
              .orElseThrow();
      out.printf(
          Locale.ROOT,
          "%-6s  %6d  %7d  %12.0f  %15d%n",
          mode.name(),
          results.getFirst()[0],
          millis,
          peak / (1024.0 * 1024),
          smallest);
    }
  }

  /** Runs one worker JVM; empty if it failed, typically by running out of heap. */
  private static Optional<long[]> spawn(Mode mode, Path file, int heapMegabytes) {
    var command = new ArrayList<String>();
    command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
    command.add("-Xmx" + heapMegabytes + "m");
    command.add("-XX:+UseSerialGC");
    command.add("-cp");
    command.add(codeSource());
    command.add(Main.class.getName());
    command.addAll(
        List.of("bench-worker", "--mode", mode.name(), "--file", file.toAbsolutePath().toString()));
    try {
      var process =
          new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
      String output =
          new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
      if (process.waitFor() != 0) {
        return Optional.empty();
      }
      return Optional.of(Arrays.stream(output.split(" ")).mapToLong(Long::parseLong).toArray());
    } catch (IOException e) {
      throw new FeedFetchException("Could not start a worker JVM: " + e.getMessage(), e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new FeedFetchException("Interrupted", e);
    }
  }

  private static String codeSource() {
    try {
      var location = Main.class.getProtectionDomain().getCodeSource().getLocation();
      return Path.of(location.toURI()).toString();
    } catch (URISyntaxException e) {
      throw new IllegalStateException(e);
    }
  }
}
