/** Secure, zero-dependency parsers for open-data XML feeds. */
module com.ninadgawad.xmlconsumer {
  requires transitive java.xml;

  exports com.ninadgawad.xmlconsumer;
  exports com.ninadgawad.xmlconsumer.security;
}
