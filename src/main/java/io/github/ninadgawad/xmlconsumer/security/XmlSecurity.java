package io.github.ninadgawad.xmlconsumer.security;

import java.io.IOException;
import java.io.InputStream;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import javax.xml.stream.XMLEventReader;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import javax.xml.stream.events.XMLEvent;
import javax.xml.stream.util.EventReaderDelegate;
import javax.xml.stream.util.StreamReaderDelegate;
import javax.xml.transform.Source;
import javax.xml.transform.sax.SAXSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathFactory;
import javax.xml.xpath.XPathFactoryConfigurationException;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

/**
 * Creates hardened XML parsers.
 *
 * <p>Every parser here rejects document type declarations and never resolves external entities,
 * which closes off XXE, server-side request forgery through entity URLs and entity-expansion
 * ("billion laughs") denial of service. The JDK's own implementations are requested explicitly, so
 * a library on the class path cannot silently swap in a parser with different defaults.
 */
public final class XmlSecurity {

  private static final String DISALLOW_DOCTYPE =
      "http://apache.org/xml/features/disallow-doctype-decl";
  private static final String GENERAL_ENTITIES =
      "http://xml.org/sax/features/external-general-entities";
  private static final String PARAMETER_ENTITIES =
      "http://xml.org/sax/features/external-parameter-entities";

  /** Stops at the first problem instead of printing to standard error and carrying on. */
  private static final ErrorHandler FAIL_FAST =
      new ErrorHandler() {
        @Override
        public void warning(SAXParseException e) {
          // Warnings do not make a document unusable.
        }

        @Override
        public void error(SAXParseException e) throws SAXException {
          throw e;
        }

        @Override
        public void fatalError(SAXParseException e) throws SAXException {
          throw e;
        }
      };

  private XmlSecurity() {}

  /** A namespace-aware DOM builder. */
  public static DocumentBuilder documentBuilder() {
    var factory = DocumentBuilderFactory.newDefaultNSInstance();
    try {
      factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      factory.setFeature(DISALLOW_DOCTYPE, true);
      factory.setFeature(GENERAL_ENTITIES, false);
      factory.setFeature(PARAMETER_ENTITIES, false);
      factory.setXIncludeAware(false);
      factory.setExpandEntityReferences(false);
      factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
      factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
      var builder = factory.newDocumentBuilder();
      builder.setErrorHandler(FAIL_FAST);
      return builder;
    } catch (ParserConfigurationException e) {
      throw unsupported(e);
    }
  }

  /** A namespace-aware SAX parser. */
  public static SAXParser saxParser() {
    var factory = SAXParserFactory.newDefaultNSInstance();
    try {
      factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      factory.setFeature(DISALLOW_DOCTYPE, true);
      factory.setFeature(GENERAL_ENTITIES, false);
      factory.setFeature(PARAMETER_ENTITIES, false);
      factory.setXIncludeAware(false);
      var parser = factory.newSAXParser();
      parser.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
      parser.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
      return parser;
    } catch (ParserConfigurationException | SAXException e) {
      throw unsupported(e);
    }
  }

  /** A StAX cursor reader that fails as soon as it meets a document type declaration. */
  public static XMLStreamReader streamReader(InputStream in) throws XMLStreamException {
    return new StreamReaderDelegate(inputFactory().createXMLStreamReader(in)) {
      @Override
      public int next() throws XMLStreamException {
        int event = super.next();
        if (event == XMLStreamConstants.DTD) {
          throw doctypeRejected();
        }
        return event;
      }
    };
  }

  /** A StAX event reader that fails as soon as it meets a document type declaration. */
  public static XMLEventReader eventReader(InputStream in) throws XMLStreamException {
    return new EventReaderDelegate(inputFactory().createXMLEventReader(in)) {
      @Override
      public XMLEvent nextEvent() throws XMLStreamException {
        return checked(super.nextEvent());
      }

      @Override
      public XMLEvent peek() throws XMLStreamException {
        return checked(super.peek());
      }

      private XMLEvent checked(XMLEvent event) throws XMLStreamException {
        if (event != null && event.getEventType() == XMLStreamConstants.DTD) {
          throw doctypeRejected();
        }
        return event;
      }
    };
  }

  /** An XPath evaluator. Only run it on documents built by {@link #documentBuilder()}. */
  public static XPath xpath() {
    var factory = XPathFactory.newDefaultInstance();
    try {
      factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
    } catch (XPathFactoryConfigurationException e) {
      throw unsupported(e);
    }
    return factory.newXPath();
  }

  /**
   * Compiles schema documents that are already in hand. Nothing is fetched while compiling, so pass
   * imported schemas before the schema that imports them.
   */
  public static Schema schema(Source... sources) throws SAXException {
    var factory = SchemaFactory.newDefaultInstance();
    factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
    factory.setFeature(DISALLOW_DOCTYPE, true);
    factory.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
    factory.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
    factory.setErrorHandler(FAIL_FAST);
    return factory.newSchema(sources);
  }

  /**
   * Validates a document against a schema, failing on the first violation.
   *
   * <p>A validator builds its own, unhardened parser for stream input, so the document is always
   * read through {@link #saxParser()} instead.
   */
  public static void validate(Schema schema, InputStream in) throws SAXException, IOException {
    var validator = schema.newValidator();
    validator.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
    validator.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
    validator.setErrorHandler(FAIL_FAST);
    validator.validate(new SAXSource(saxParser().getXMLReader(), new InputSource(in)));
  }

  private static XMLInputFactory inputFactory() {
    var factory = XMLInputFactory.newDefaultFactory();
    factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
    factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
    return factory;
  }

  private static XMLStreamException doctypeRejected() {
    return new XMLStreamException("Document type declarations are not allowed");
  }

  private static IllegalStateException unsupported(Exception cause) {
    return new IllegalStateException("The JDK XML parser rejected a security setting", cause);
  }
}
