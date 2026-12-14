package io.github.ninadgawad.xmlconsumer;

/** Root of every failure this library reports. */
public abstract sealed class XmlConsumerException extends RuntimeException
    permits FeedFetchException, FeedParseException, FeedValidationException {

  private static final long serialVersionUID = 1L;

  XmlConsumerException(String message, Throwable cause) {
    super(message, cause);
  }
}
