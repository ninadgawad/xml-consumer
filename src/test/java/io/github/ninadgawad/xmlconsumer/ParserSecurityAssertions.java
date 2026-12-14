package io.github.ninadgawad.xmlconsumer;

import static io.github.ninadgawad.xmlconsumer.security.Payloads.stream;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.ninadgawad.xmlconsumer.security.Payloads;
import java.io.IOException;
import java.nio.file.Path;

/** Checks that a feed parser refuses hostile documents dressed up as its own feed. */
public final class ParserSecurityAssertions {

  private ParserSecurityAssertions() {}

  public static void assertRejectsAttacks(
      FeedParser<?> parser, Path temp, String rootOpen, String rootClose) throws IOException {
    String xxe = Payloads.xxe(temp, rootOpen, rootClose);
    String laughs = Payloads.billionLaughs(rootOpen, rootClose);

    assertThatThrownBy(() -> parser.parse(stream(xxe)).toList())
        .isInstanceOf(FeedParseException.class)
        .message()
        .doesNotContain(Payloads.SECRET);
    assertThatThrownBy(() -> parser.parse(stream(laughs)).toList())
        .isInstanceOf(FeedParseException.class);
  }
}
