/** Secure, zero-dependency parsers for open-data XML feeds. */
module io.github.ninadgawad.xmlconsumer {
  requires java.management;
  requires java.net.http;
  requires transitive java.xml;

  exports io.github.ninadgawad.xmlconsumer;
  exports io.github.ninadgawad.xmlconsumer.alerts;
  exports io.github.ninadgawad.xmlconsumer.label;
  exports io.github.ninadgawad.xmlconsumer.http;
  exports io.github.ninadgawad.xmlconsumer.metar;
  exports io.github.ninadgawad.xmlconsumer.output;
  exports io.github.ninadgawad.xmlconsumer.quakes;
  exports io.github.ninadgawad.xmlconsumer.security;
}
