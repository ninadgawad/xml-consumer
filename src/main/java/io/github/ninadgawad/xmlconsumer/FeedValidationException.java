package io.github.ninadgawad.xmlconsumer;

/** A document does not conform to its XML schema. */
public final class FeedValidationException extends XmlConsumerException {

  private static final long serialVersionUID = 1L;

  public FeedValidationException(String message) {
    super(message, null);
  }

  public FeedValidationException(String message, Throwable cause) {
    super(message, cause);
  }
}
