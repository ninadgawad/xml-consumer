package io.github.ninadgawad.xmlconsumer.security;

import static io.github.ninadgawad.xmlconsumer.security.Payloads.stream;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import javax.xml.transform.stream.StreamSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

class XmlSecurityTest {

  @TempDir Path temp;

  /** Every way the library can read a document. */
  enum Parser {
    DOM {
      @Override
      void read(String xml) throws Exception {
        XmlSecurity.documentBuilder().parse(stream(xml));
      }
    },
    SAX {
      @Override
      void read(String xml) throws Exception {
        XmlSecurity.saxParser().parse(stream(xml), new DefaultHandler());
      }
    },
    STAX_CURSOR {
      @Override
      void read(String xml) throws Exception {
        var reader = XmlSecurity.streamReader(stream(xml));
        while (reader.hasNext()) {
          reader.next();
        }
      }
    },
    STAX_EVENT {
      @Override
      void read(String xml) throws Exception {
        var reader = XmlSecurity.eventReader(stream(xml));
        while (reader.hasNext()) {
          reader.nextEvent();
        }
      }
    },
    SCHEMA_VALIDATOR {
      @Override
      void read(String xml) throws Exception {
        String xsd =
            "<xs:schema xmlns:xs='http://www.w3.org/2001/XMLSchema'>"
                + "<xs:element name='r' type='xs:string'/></xs:schema>";
        var schema = XmlSecurity.schema(new StreamSource(new StringReader(xsd)));
        XmlSecurity.validate(schema, stream(xml));
      }
    };

    abstract void read(String xml) throws Exception;
  }

  @ParameterizedTest
  @EnumSource(Parser.class)
  void readsAnOrdinaryDocument(Parser parser) throws Exception {
    parser.read("<r>hello &amp; goodbye</r>");
  }

  @ParameterizedTest
  @EnumSource(Parser.class)
  void rejectsExternalEntities(Parser parser) throws IOException {
    String payload = Payloads.xxe(temp, "<r>", "</r>");

    assertThatThrownBy(() -> parser.read(payload))
        .isInstanceOf(Exception.class)
        .message()
        .doesNotContain(Payloads.SECRET);
  }

  @ParameterizedTest
  @EnumSource(Parser.class)
  void rejectsBillionLaughs(Parser parser) {
    String payload = Payloads.billionLaughs("<r>", "</r>");

    assertThatThrownBy(() -> parser.read(payload)).isInstanceOf(Exception.class);
  }

  @ParameterizedTest
  @EnumSource(Parser.class)
  void rejectsAHarmlessDoctypeToo(Parser parser) {
    assertThatThrownBy(() -> parser.read("<!DOCTYPE r><r/>")).isInstanceOf(Exception.class);
  }

  @Test
  void schemaCompilationDoesNotFetchImports() {
    String xsd =
        "<xs:schema xmlns:xs='http://www.w3.org/2001/XMLSchema'>"
            + "<xs:include schemaLocation='https://example.invalid/other.xsd'/></xs:schema>";

    assertThatThrownBy(() -> XmlSecurity.schema(new StreamSource(new StringReader(xsd))))
        .isInstanceOf(SAXException.class);
  }

  @Test
  void onlyXmlSecurityCreatesParserFactories() throws IOException {
    var factoryCall =
        Pattern.compile(
            "(DocumentBuilderFactory|SAXParserFactory|XMLInputFactory|SchemaFactory"
                + "|XPathFactory|TransformerFactory|XMLReaderFactory)\\s*\\.\\s*(new|create)");
    var offenders = new ArrayList<Path>();
    List<Path> sources;
    try (var paths = Files.walk(Path.of("src", "main", "java"))) {
      sources = paths.filter(p -> p.toString().endsWith(".java")).toList();
    }
    for (Path source : sources) {
      if (!source.endsWith("XmlSecurity.java")
          && factoryCall.matcher(Files.readString(source)).find()) {
        offenders.add(source);
      }
    }

    assertThat(sources).isNotEmpty();
    assertThat(offenders).isEmpty();
  }
}
