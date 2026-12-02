package com.chat.server.socket;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.enums.ErrorCode;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.JsonLineReader;
import com.chat.common.protocol.MessageTooLargeException;
import com.chat.common.protocol.ProtocolConstants;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionDispatcher;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

@Component
public class TcpSocketServer implements SmartLifecycle {
  private static final Logger log = LoggerFactory.getLogger(TcpSocketServer.class);

  private final int configuredPort;
  private final ActionDispatcher dispatcher;
  private final ObjectMapper mapper;
  private final ExecutorService acceptor =
      Executors.newSingleThreadExecutor(r -> new Thread(r, "chat-acceptor"));
  private final ExecutorService workers =
      Executors.newCachedThreadPool(r -> new Thread(r, "chat-client"));

  private volatile boolean running;
  private ServerSocket serverSocket;

  public TcpSocketServer(
      @Value("${chat.server.port:5051}") int port,
      ActionDispatcher dispatcher,
      ObjectMapper mapper) {
    this.configuredPort = port;
    this.dispatcher = dispatcher;
    this.mapper = mapper;
  }

  @Override
  public synchronized void start() {
    if (running) {
      return;
    }
    try {
      serverSocket = new ServerSocket(configuredPort);
      running = true;
      acceptor.submit(this::acceptLoop);
      log.info("TCP chat server listening on port {}", getPort());
    } catch (IOException exception) {
      throw new IllegalStateException("Could not start TCP server", exception);
    }
  }

  private void acceptLoop() {
    while (running) {
      try {
        Socket client = serverSocket.accept();
        try {
          workers.execute(() -> serve(client));
        } catch (RejectedExecutionException exception) {
          closeQuietly(client);
          log.warn("Rejected connection: server is at capacity");
        }
      } catch (IOException exception) {
        if (running) {
          log.error("Failed to accept TCP client", exception);
        }
      }
    }
  }

  private void serve(Socket client) {
    try (client;
        Reader reader =
            new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8);
        BufferedWriter writer =
            new BufferedWriter(
                new OutputStreamWriter(client.getOutputStream(), StandardCharsets.UTF_8))) {
      while (running) {
        String line;
        try {
          line = JsonLineReader.readLine(reader, ProtocolConstants.MAX_MESSAGE_CHARS);
        } catch (MessageTooLargeException exception) {
          writeLine(
              writer,
              new ResponseEnvelope(
                  null,
                  false,
                  null,
                  ErrorCode.MESSAGE_TOO_LARGE,
                  "Protocol message is too large"));
          return;
        }
        if (line == null) {
          return;
        }
        writeLine(writer, handle(line));
      }
    } catch (IOException exception) {
      log.debug("Client disconnected: {}", exception.getMessage());
    }
  }

  private ResponseEnvelope handle(String jsonLine) {
    try {
      RequestEnvelope request = ProtocolValidator.parseRequest(mapper, jsonLine);
      return dispatcher.dispatch(request);
    } catch (ProtocolValidationException exception) {
      return new ResponseEnvelope(
          exception.requestId(),
          false,
          null,
          exception.errorCode(),
          exception.getMessage());
    } catch (Exception exception) {
      log.warn("Could not process protocol message: {}", exception.getMessage());
      return new ResponseEnvelope(
          null, false, null, ErrorCode.INVALID_JSON, "Malformed JSON protocol message");
    }
  }

  private void writeLine(BufferedWriter writer, ResponseEnvelope response) throws IOException {
    writer.write(serialize(response));
    writer.newLine();
    writer.flush();
  }

  private String serialize(ResponseEnvelope response) {
    try {
      return mapper.writeValueAsString(response);
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException("Could not serialize protocol response", exception);
    }
  }

  private void closeQuietly(Socket socket) {
    try {
      socket.close();
    } catch (IOException ignored) {
      // Nothing useful to do while shutting down a rejected connection.
    }
  }

  @Override
  public synchronized void stop() {
    running = false;
    try {
      if (serverSocket != null) {
        serverSocket.close();
      }
    } catch (IOException ignored) {
      // The socket is being closed as part of shutdown anyway.
    }
    acceptor.shutdownNow();
    workers.shutdownNow();
  }

  @Override
  public boolean isRunning() {
    return running;
  }

  @Override
  public int getPhase() {
    return Integer.MAX_VALUE;
  }

  public int getPort() {
    return serverSocket == null ? configuredPort : serverSocket.getLocalPort();
  }
}
