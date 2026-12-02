package com.chat.common.enums;

/** Error codes that can appear in a protocol response. */
public enum ErrorCode {
  INVALID_JSON,
  INVALID_REQUEST,
  MESSAGE_TOO_LARGE,
  UNKNOWN_ACTION,
  INVALID_PAYLOAD,
  VALIDATION_FAILED,
  ALREADY_EXISTS,
  UNSUPPORTED_OPERATION,
  INTERNAL_ERROR
}
