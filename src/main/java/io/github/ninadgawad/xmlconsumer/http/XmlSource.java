package io.github.ninadgawad.xmlconsumer.http;

import io.github.ninadgawad.xmlconsumer.FeedFetchException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.zip.GZIPInputStream;

/**
 * Downloads XML documents over HTTP.
 *
 * <p>A response is always saved to disk before it is handed to a parser. That keeps network errors
 * apart from parse errors and lets large documents be streamed without being held in memory.
 */
public final class XmlSource implements AutoCloseable {

  private static final long MAX_DOCUMENT_BYTES = 512L * 1024 * 1024;

  /**
   * Settings for an {@link XmlSource}.
   *
   * @param userAgent sent with every request
   * @param cacheDirectory where responses are cached, or empty to disable caching
   * @param timeout the longest a single download may take
   * @param limiter applied before every request that reaches the network
   * @param clock decides which day a cache entry belongs to and how old it is
   */
  public record Options(
      String userAgent,
      Optional<Path> cacheDirectory,
      Duration timeout,
      TokenBucket limiter,
      Clock clock) {

    public Options {
      Objects.requireNonNull(userAgent);
      Objects.requireNonNull(cacheDirectory);
      Objects.requireNonNull(timeout);
      Objects.requireNonNull(limiter);
      Objects.requireNonNull(clock);
    }
  }

  private final Options options;
  private final HttpClient client;

  public XmlSource(Options options) {
    this.options = options;
    this.client =
        HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
  }

  /** The default cache location, {@code ~/.cache/xml-consumer}. */
  public static Path defaultCacheDirectory() {
    return Path.of(System.getProperty("user.home"), ".cache", "xml-consumer");
  }

  /**
   * Opens the document at a URL.
   *
   * @param uri an {@code http} or {@code https} URL
   * @param maxAge how old a cached copy from today may be and still be used
   * @return the decompressed document; the caller closes it
   * @throws FeedFetchException if the document cannot be retrieved
   */
  public InputStream open(URI uri, Duration maxAge) {
    String scheme = uri.getScheme();
    if (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme)) {
      throw new FeedFetchException("Only http and https URLs can be fetched: " + uri);
    }
    try {
      Optional<Path> entry = options.cacheDirectory().map(dir -> cacheEntry(dir, uri));
      if (entry.isPresent() && isFresh(entry.get(), maxAge)) {
        return Files.newInputStream(entry.get());
      }
      if (entry.isPresent()) {
        Path target = entry.get();
        Files.createDirectories(target.getParent());
        Path download = Files.createTempFile(target.getParent(), "download", ".tmp");
        try {
          download(uri, download);
          Files.move(download, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
          Files.deleteIfExists(download);
        }
        return Files.newInputStream(target);
      }
      Path download = Files.createTempFile("xml-consumer", ".xml");
      try {
        download(uri, download);
        return Files.newInputStream(download, StandardOpenOption.DELETE_ON_CLOSE);
      } catch (IOException | RuntimeException e) {
        Files.deleteIfExists(download);
        throw e;
      }
    } catch (IOException e) {
      throw new FeedFetchException("Could not read " + uri + ": " + e.getMessage(), e);
    }
  }

  @Override
  public void close() {
    client.close();
  }

  private Path cacheEntry(Path directory, URI uri) {
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256")
              .digest(uri.toString().getBytes(StandardCharsets.UTF_8));
      String day = LocalDate.ofInstant(options.clock().instant(), ZoneOffset.UTC).toString();
      return directory.resolve(day).resolve(HexFormat.of().formatHex(digest) + ".xml");
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("Every JDK provides SHA-256", e);
    }
  }

  private boolean isFresh(Path entry, Duration maxAge) throws IOException {
    return Files.isRegularFile(entry)
        && Files.getLastModifiedTime(entry)
            .toInstant()
            .isAfter(options.clock().instant().minus(maxAge));
  }

  /** Downloads a URL and writes the decompressed body to {@code target}. */
  private void download(URI uri, Path target) throws IOException {
    var request =
        HttpRequest.newBuilder(uri)
            .header("User-Agent", options.userAgent())
            .header("Accept-Encoding", "gzip")
            .timeout(options.timeout())
            .build();
    Path raw = Files.createTempFile("xml-consumer", ".raw");
    try {
      HttpResponse<Path> response = send(uri, request, raw);
      if (response.statusCode() != 200) {
        throw new FeedFetchException("HTTP " + response.statusCode() + " from " + uri);
      }
      String encoding = response.headers().firstValue("Content-Encoding").orElse("identity");
      try (InputStream body = decode(uri, encoding, Files.newInputStream(raw))) {
        Files.copy(
            new LimitedInputStream(body, MAX_DOCUMENT_BYTES),
            target,
            StandardCopyOption.REPLACE_EXISTING);
      }
    } finally {
      Files.deleteIfExists(raw);
    }
  }

  private HttpResponse<Path> send(URI uri, HttpRequest request, Path raw) {
    try {
      options.limiter().acquire();
      var pending = client.sendAsync(request, HttpResponse.BodyHandlers.ofFile(raw));
      try {
        // The request timeout only covers the response headers; this bounds the whole body.
        return pending.get(options.timeout().toMillis(), TimeUnit.MILLISECONDS);
      } finally {
        pending.cancel(true);
      }
    } catch (TimeoutException e) {
      throw new FeedFetchException("Timed out downloading " + uri, e);
    } catch (ExecutionException e) {
      throw new FeedFetchException("Could not download " + uri + ": " + e.getCause(), e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new FeedFetchException("Interrupted while downloading " + uri, e);
    }
  }

  private static InputStream decode(URI uri, String encoding, InputStream body) throws IOException {
    return switch (encoding) {
      case "identity" -> body;
      case "gzip", "x-gzip" -> new GZIPInputStream(body);
      default -> {
        body.close();
        throw new FeedFetchException("Unsupported content encoding '" + encoding + "' from " + uri);
      }
    };
  }
}
