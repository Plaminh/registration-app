package com.chat.server.handler;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.exception.ProtocolValidationException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

@Component
public class ActionDispatcher {
  private static final Logger log = LoggerFactory.getLogger(ActionDispatcher.class);

  private final Map<ActionType, ActionHandler> handlers = new EnumMap<>(ActionType.class);

  public ActionDispatcher(List<ActionHandler> handlers) {
    for (ActionHandler handler : handlers) {
      for (ActionType action : handler.actions()) {
        this.handlers.put(action, handler);
      }
    }
  }

  public ResponseEnvelope dispatch(RequestEnvelope request) {
    ActionType action = request.action();
    if (action == null) {
      return error(request.requestId(), ErrorCode.INVALID_REQUEST, "action is required");
    }
    ActionHandler handler = handlers.get(action);
    if (handler == null) {
      return error(
          request.requestId(), ErrorCode.UNSUPPORTED_OPERATION, "Operation not implemented yet");
    }
    try {
      return handler.handle(request);
    } catch (ProtocolValidationException exception) {
      return error(request.requestId(), exception.errorCode(), exception.getMessage());
    } catch (DuplicateKeyException exception) {
      return error(
          request.requestId(), ErrorCode.ALREADY_EXISTS, "Username or email already exists");
    } catch (IllegalArgumentException exception) {
      return error(
          request.requestId(),
          ErrorCode.VALIDATION_FAILED,
          exception.getMessage() != null ? exception.getMessage() : "Invalid request arguments");
    } catch (Exception exception) {
      log.error(
          "Unhandled exception processing action {} for requestId {}",
          action,
          request.requestId(),
          exception);
      return error(
          request.requestId(), ErrorCode.INTERNAL_ERROR, "An internal server error occurred");
    }
  }

  private ResponseEnvelope error(String requestId, ErrorCode code, String message) {
    return new ResponseEnvelope(requestId, false, null, code, message);
  }
}
