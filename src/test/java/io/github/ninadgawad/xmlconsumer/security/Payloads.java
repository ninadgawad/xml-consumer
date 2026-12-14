package io.github.ninadgawad.xmlconsumer.security;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Hostile documents shared by the security tests. */
public final class Payloads {

  /** Text that must never appear in a parsed result. */
  public static final String SECRET = "TOP-SECRET-7f3a";

  private Payloads() {}

  /** A document that tries to read a local file through an external entity. */
  public static String xxe(Path directory, String rootOpen, String rootClose) throws IOException {
    Path secret = Files.writeString(directory.resolve("secret.txt"), SECRET);
    return "<?xml version=\"1.0\"?><!DOCTYPE r [<!ENTITY xxe SYSTEM \""
        + secret.toUri()
        + "\">]>"
        + rootOpen
        + "&xxe;"
        + rootClose;
  }

  /** The classic exponential entity expansion attack. */
  public static String billionLaughs(String rootOpen, String rootClose) {
    var dtd = new StringBuilder("<?xml version=\"1.0\"?><!DOCTYPE r [<!ENTITY a0 \"lol\">");
    for (int i = 1; i <= 9; i++) {
      dtd.append("<!ENTITY a").append(i).append(" \"");
      dtd.append(("&a" + (i - 1) + ";").repeat(10)).append("\">");
    }
    return dtd.append("]>").append(rootOpen).append("&a9;").append(rootClose).toString();
  }

  public static InputStream stream(String xml) {
    return new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8));
  }
}
