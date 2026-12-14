package io.github.ninadgawad.xmlconsumer;

/** A feed could not be retrieved: network failure, timeout, HTTP error or unreadable file. */
public final class FeedFetchException extends XmlConsumerException {

  private static final long serialVersionUID = 1L;

  public FeedFetchException(String message) {
    super(message, null);
  }

  public FeedFetchException(String message, Throwable cause) {
    super(message, cause);
  }
}
