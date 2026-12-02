package com.chat.server.handler;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.enums.ActionType;
import java.util.List;

public interface ActionHandler {
  ActionType action();

  default List<ActionType> actions() {
    return action() == null ? List.of() : List.of(action());
  }

  ResponseEnvelope handle(RequestEnvelope request) throws Exception;
}
