package io.github.ninadgawad.xmlconsumer.cli;

/** The command line could not be understood. */
final class UsageException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  UsageException(String message) {
    super(message);
  }
}
