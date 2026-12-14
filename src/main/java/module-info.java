/** Secure, zero-dependency parsers for open-data XML feeds. */
module com.ninadgawad.xmlconsumer {
  requires java.management;
  requires java.net.http;
  requires transitive java.xml;

  exports com.ninadgawad.xmlconsumer;
  exports com.ninadgawad.xmlconsumer.alerts;
  exports com.ninadgawad.xmlconsumer.label;
  exports com.ninadgawad.xmlconsumer.http;
  exports com.ninadgawad.xmlconsumer.metar;
  exports com.ninadgawad.xmlconsumer.output;
  exports com.ninadgawad.xmlconsumer.quakes;
  exports com.ninadgawad.xmlconsumer.security;
}
