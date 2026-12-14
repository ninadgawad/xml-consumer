package io.github.ninadgawad.xmlconsumer;

/** A document is malformed, unsafe or not shaped like the expected feed. */
public final class FeedParseException extends XmlConsumerException {

  private static final long serialVersionUID = 1L;

  public FeedParseException(String message) {
    super(message, null);
  }

  public FeedParseException(String message, Throwable cause) {
    super(message, cause);
  }
}
