package io.github.ninadgawad.xmlconsumer.quakes;

import io.github.ninadgawad.xmlconsumer.FeedParseException;
import io.github.ninadgawad.xmlconsumer.FeedValidationException;
import io.github.ninadgawad.xmlconsumer.security.XmlSecurity;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

/** The QuakeML 1.2 XML schema, published by ETH Zurich. */
public final class QuakeSchema {

  /** The root schema. */
  public static final URI ROOT_URL = URI.create("https://quake.ethz.ch/schema/xsd/QuakeML-1.2.xsd");

  /** The Basic Event Description schema that the root schema imports. */
  public static final URI BED_URL =
      URI.create("https://quake.ethz.ch/schema/xsd/QuakeML-BED-1.2.xsd");

  private final Schema schema;

  private QuakeSchema(Schema schema) {
    this.schema = schema;
  }

  /** Compiles the two schema documents. */
  public static QuakeSchema compile(InputStream bed, InputStream root) {
    try {
      return new QuakeSchema(XmlSecurity.schema(new StreamSource(bed), new StreamSource(root)));
    } catch (SAXException e) {
      throw new FeedParseException("Could not compile the QuakeML schema: " + e.getMessage(), e);
    }
  }

  /**
   * Checks a document against the schema.
   *
   * @throws FeedValidationException at the first violation
   */
  public void validate(InputStream document) {
    try {
      XmlSecurity.validate(schema, document);
    } catch (SAXParseException e) {
      throw new FeedValidationException(
          "Invalid at line %d, column %d: %s"
              .formatted(e.getLineNumber(), e.getColumnNumber(), e.getMessage()),
          e);
    } catch (SAXException | IOException e) {
      throw new FeedValidationException("Validation failed: " + e.getMessage(), e);
    }
  }
}
