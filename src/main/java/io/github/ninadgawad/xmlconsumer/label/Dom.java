package io.github.ninadgawad.xmlconsumer.label;

import io.github.ninadgawad.xmlconsumer.FeedParseException;
import io.github.ninadgawad.xmlconsumer.security.XmlSecurity;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import java.util.List;
import java.util.stream.IntStream;
import javax.xml.XMLConstants;
import javax.xml.namespace.NamespaceContext;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpressionException;
import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/** The small amount of DOM and XPath plumbing the two DailyMed parsers share. */
final class Dom {

  /** XPath has no default namespace, so HL7 version 3 has to be given a prefix. */
  private static final NamespaceContext NAMESPACES =
      new NamespaceContext() {
        private static final String HL7 = "urn:hl7-org:v3";

        @Override
        public String getNamespaceURI(String prefix) {
          return "v3".equals(prefix) ? HL7 : XMLConstants.NULL_NS_URI;
        }

        @Override
        public String getPrefix(String namespaceUri) {
          return HL7.equals(namespaceUri) ? "v3" : null;
        }

        @Override
        public Iterator<String> getPrefixes(String namespaceUri) {
          return HL7.equals(namespaceUri) ? List.of("v3").iterator() : List.<String>of().iterator();
        }
      };

  private final XPath xpath = XmlSecurity.xpath();

  Dom() {
    xpath.setNamespaceContext(NAMESPACES);
  }

  static Document read(InputStream in) {
    try {
      return XmlSecurity.documentBuilder().parse(in);
    } catch (SAXException | IOException e) {
      throw new FeedParseException("Not a readable XML document: " + e.getMessage(), e);
    }
  }

  /** The string value of an expression, trimmed, with runs of white space collapsed. */
  String text(Node context, String expression) {
    try {
      return xpath.evaluate(expression, context).strip().replaceAll("\\s+", " ");
    } catch (XPathExpressionException e) {
      throw new IllegalStateException("Invalid XPath: " + expression, e);
    }
  }

  List<Node> nodes(Node context, String expression) {
    try {
      var result = (NodeList) xpath.evaluate(expression, context, XPathConstants.NODESET);
      return IntStream.range(0, result.getLength()).mapToObj(result::item).toList();
    } catch (XPathExpressionException e) {
      throw new IllegalStateException("Invalid XPath: " + expression, e);
    }
  }
}
