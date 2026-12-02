package com.chat.common.protocol;

/** Raised when a single protocol line exceeds the configured character limit. */
public final class MessageTooLargeException extends Exception {
  public MessageTooLargeException(String message) {
    super(message);
  }
}
