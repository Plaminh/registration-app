package com.chat.common.protocol;

import java.io.IOException;
import java.io.Reader;
import java.util.Objects;

/**
 * Reads one newline-delimited protocol message while enforcing a maximum line length.
 *
 * <p>The JDK {@link java.io.BufferedReader#readLine()} cannot bound the amount of data it reads, so
 * this reader consumes one character at a time and aborts as soon as a line grows too large.
 */
public final class JsonLineReader {
  private JsonLineReader() {}

  /**
   * Reads a single line, without the trailing {@code \n} and an optional preceding {@code \r}.
   *
   * @return the line, or {@code null} at end of stream when nothing was read
   * @throws MessageTooLargeException when the line contains more than {@code maxChars} characters
   */
  public static String readLine(Reader reader, int maxChars)
      throws IOException, MessageTooLargeException {
    Objects.requireNonNull(reader, "reader");
    if (maxChars < 0) {
      throw new IllegalArgumentException("maxChars must not be negative");
    }
    StringBuilder line = new StringBuilder();
    int character;
    while ((character = reader.read()) != -1) {
      if (character == '\n') {
        return finishLine(line, maxChars);
      }
      line.append((char) character);
      if (line.length() > maxChars) {
        boolean couldBeCarriageReturn = line.charAt(line.length() - 1) == '\r';
        if (!couldBeCarriageReturn || line.length() > maxChars + 1) {
          throw tooLarge(maxChars);
        }
      }
    }
    if (line.isEmpty()) {
      return null;
    }
    return finishLine(line, maxChars);
  }

  private static String finishLine(StringBuilder line, int maxChars)
      throws MessageTooLargeException {
    int length = line.length();
    if (length > 0 && line.charAt(length - 1) == '\r') {
      length--;
    }
    if (length > maxChars) {
      throw tooLarge(maxChars);
    }
    return line.substring(0, length);
  }

  private static MessageTooLargeException tooLarge(int maxChars) {
    return new MessageTooLargeException(
        "Protocol message exceeds the maximum of " + maxChars + " characters");
  }
}
