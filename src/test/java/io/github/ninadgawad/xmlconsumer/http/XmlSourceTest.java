package io.github.ninadgawad.xmlconsumer.http;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import io.github.ninadgawad.xmlconsumer.FeedFetchException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class XmlSourceTest {

  private static final Duration HOUR = Duration.ofHours(1);

  @TempDir Path temp;

  private final AtomicInteger hits = new AtomicInteger();
  private final AtomicReference<String> userAgent = new AtomicReference<>();
  private HttpServer server;

  @BeforeEach
  void startServer() throws IOException {
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext(
        "/",
        exchange -> {
          hits.incrementAndGet();
          userAgent.set(exchange.getRequestHeaders().getFirst("User-Agent"));
          String path = exchange.getRequestURI().getPath();
          byte[] body = "<r/>".getBytes(UTF_8);
          if (path.equals("/gzip")) {
            var compressed = new ByteArrayOutputStream();
            try (var gzip = new GZIPOutputStream(compressed)) {
              gzip.write(body);
            }
            body = compressed.toByteArray();
            exchange.getResponseHeaders().add("Content-Encoding", "gzip");
          } else if (path.equals("/brotli")) {
            exchange.getResponseHeaders().add("Content-Encoding", "br");
          }
          exchange.sendResponseHeaders(path.equals("/missing") ? 404 : 200, body.length);
          try (var out = exchange.getResponseBody()) {
            out.write(body);
          }
        });
    server.start();
  }

  @AfterEach
  void stopServer() {
    server.stop(0);
  }

  private XmlSource source(Optional<Path> cache) {
    return new XmlSource(
        new XmlSource.Options(
            "test-agent",
            cache,
            Duration.ofSeconds(10),
            new TokenBucket(10, 100),
            Clock.systemUTC()));
  }

  private URI url(String path) {
    return URI.create(
        "http://"
            + server.getAddress().getHostString()
            + ":"
            + server.getAddress().getPort()
            + path);
  }

  private String read(XmlSource source, String path, Duration maxAge) throws IOException {
    try (InputStream in = source.open(url(path), maxAge)) {
      return new String(in.readAllBytes(), UTF_8);
    }
  }

  @Test
  void sendsTheUserAgentAndDecompressesGzip() throws IOException {
    try (var source = source(Optional.empty())) {
      assertThat(read(source, "/gzip", HOUR)).isEqualTo("<r/>");
      assertThat(userAgent).hasValue("test-agent");
    }
  }

  @Test
  void servesAFreshEntryFromTheCache() throws IOException {
    try (var source = source(Optional.of(temp))) {
      read(source, "/plain", HOUR);
      assertThat(read(source, "/plain", HOUR)).isEqualTo("<r/>");
      assertThat(hits).hasValue(1);

      read(source, "/plain", Duration.ZERO);
      assertThat(hits).hasValue(2);
    }
  }

  @Test
  void skipsTheCacheWhenDisabled() throws IOException {
    try (var source = source(Optional.empty())) {
      read(source, "/plain", HOUR);
      read(source, "/plain", HOUR);
      assertThat(hits).hasValue(2);
    }
  }

  @Test
  void turnsHttpErrorsIntoClearExceptions() {
    try (var source = source(Optional.of(temp))) {
      assertThatThrownBy(() -> source.open(url("/missing"), HOUR))
          .isInstanceOf(FeedFetchException.class)
          .hasMessageContaining("HTTP 404");
    }
  }

  @Test
  void rejectsEncodingsItCannotRead() {
    try (var source = source(Optional.empty())) {
      assertThatThrownBy(() -> source.open(url("/brotli"), HOUR))
          .isInstanceOf(FeedFetchException.class)
          .hasMessageContaining("br");
    }
  }

  @Test
  void refusesNonHttpUrls() {
    try (var source = source(Optional.empty())) {
      assertThatThrownBy(() -> source.open(URI.create("file:///etc/passwd"), HOUR))
          .isInstanceOf(FeedFetchException.class);
    }
  }

  @Test
  void limitsDocumentSize() {
    var limited = new LimitedInputStream(new java.io.ByteArrayInputStream(new byte[10]), 4);

    assertThatThrownBy(limited::readAllBytes).isInstanceOf(IOException.class);
  }
}
