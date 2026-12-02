package com.chat.user.network;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.enums.ActionType;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Sends single-line JSON requests over TCP and matches responses to pending requests by requestId.
 */
public final class SocketClient implements AutoCloseable {
  private static final Logger LOGGER = Logger.getLogger(SocketClient.class.getName());
  private static final String CONFIG_PROPERTY = "chat.client.config";
  private static final String DEFAULT_CONFIG_FILE = "client.properties";
  private static final String DEFAULT_HOST = "localhost";
  private static final int DEFAULT_PORT = 5051;
  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);

  private final ObjectMapper mapper =
      JsonMapper.builder()
          .addModule(new JavaTimeModule())
          .disable(DeserializationFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
          .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
          .build();
  private final Map<String, CompletableFuture<ResponseEnvelope>> pendingRequests =
      new ConcurrentHashMap<>();
  private final Object writeLock = new Object();

  private Socket socket;
  private BufferedWriter writer;
  private Thread readerThread;
  private volatile boolean connected;

  /** Connects using {@code client.properties}, or {@code localhost:5051} when it is absent. */
  public void connect() throws IOException {
    ClientConfiguration configuration = loadConfiguration();
    connect(configuration.host(), configuration.port());
  }

  public synchronized void connect(String host, int port) throws IOException {
    if (connected) {
      return;
    }
    int timeoutMillis = (int) CONNECT_TIMEOUT.toMillis();
    Socket newSocket = new Socket();
    newSocket.connect(new InetSocketAddress(host, port), timeoutMillis);
    socket = newSocket;
    writer =
        new BufferedWriter(
            new OutputStreamWriter(newSocket.getOutputStream(), StandardCharsets.UTF_8));
    connected = true;

    readerThread = new Thread(this::listenLoop, "user-socket-client-reader");
    readerThread.setDaemon(true);
    readerThread.start();
  }

  public CompletableFuture<ResponseEnvelope> sendAsync(ActionType action, Object payload) {
    if (!connected) {
      return CompletableFuture.failedFuture(new IOException("Socket is not connected"));
    }
    String requestId = UUID.randomUUID().toString();
    CompletableFuture<ResponseEnvelope> future = new CompletableFuture<>();
    pendingRequests.put(requestId, future);

    try {
      JsonNode dataNode =
          payload != null ? mapper.valueToTree(payload) : mapper.createObjectNode();
      RequestEnvelope envelope = new RequestEnvelope(requestId, action, dataNode);
      String line = mapper.writeValueAsString(envelope);

      synchronized (writeLock) {
        if (!connected || writer == null) {
          throw new IOException("Socket is not connected");
        }
        writer.write(line);
        writer.newLine();
        writer.flush();
      }
    } catch (Exception exception) {
      pendingRequests.remove(requestId);
      future.completeExceptionally(exception);
    }
    return future;
  }

  public CompletableFuture<ResponseEnvelope> sendAsyncConnecting(
      ActionType action, Object payload) {
    return CompletableFuture.runAsync(
            () -> {
              if (!isConnected()) {
                try {
                  connect();
                } catch (IOException exception) {
                  throw new UncheckedIOException(exception);
                }
              }
            })
        .thenCompose(ignored -> sendAsync(action, payload));
  }

  public boolean isConnected() {
    return connected && socket != null && !socket.isClosed();
  }

  @Override
  public synchronized void close() {
    connected = false;
    Thread thread = readerThread;
    readerThread = null;
    if (thread != null) {
      thread.interrupt();
    }
    try {
      if (writer != null) {
        writer.close();
      }
    } catch (IOException exception) {
      LOGGER.fine("Could not close the socket writer: " + exception.getMessage());
    }
    try {
      if (socket != null) {
        socket.close();
      }
    } catch (IOException exception) {
      LOGGER.fine("Could not close the socket: " + exception.getMessage());
    }
    writer = null;
    socket = null;
    pendingRequests.forEach(
        (requestId, future) ->
            future.completeExceptionally(new IOException("Socket client was closed")));
    pendingRequests.clear();
  }

  private void listenLoop() {
    Socket activeSocket = socket;
    if (activeSocket == null) {
      return;
    }
    try (BufferedReader reader =
        new BufferedReader(
            new InputStreamReader(activeSocket.getInputStream(), StandardCharsets.UTF_8))) {
      String line;
      while (connected && (line = reader.readLine()) != null) {
        processIncomingLine(line);
      }
    } catch (IOException exception) {
      if (connected) {
        LOGGER.warning("Connection to the server was lost: " + exception.getMessage());
      }
    } finally {
      connected = false;
    }
  }

  private void processIncomingLine(String line) {
    try {
      JsonNode tree = mapper.readTree(line);
      if (tree != null && tree.hasNonNull("requestId")) {
        ResponseEnvelope response = mapper.readValue(line, ResponseEnvelope.class);
        CompletableFuture<ResponseEnvelope> future = pendingRequests.remove(response.requestId());
        if (future != null) {
          future.complete(response);
        }
      }
    } catch (Exception exception) {
      // Only the length is logged: the line may contain sensitive registration data.
      LOGGER.warning("Could not process a response line (length=" + line.length() + ")");
    }
  }

  private ClientConfiguration loadConfiguration() {
    Properties properties = new Properties();
    Path path = Path.of(System.getProperty(CONFIG_PROPERTY, DEFAULT_CONFIG_FILE));
    if (Files.isRegularFile(path)) {
      try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
        properties.load(reader);
      } catch (IOException exception) {
        LOGGER.warning("Could not read client configuration " + path + ": " + exception.getMessage());
      }
    }

    String host = properties.getProperty("chat.server.host", DEFAULT_HOST).trim();
    if (host.isEmpty()) {
      host = DEFAULT_HOST;
    }
    int port = DEFAULT_PORT;
    String portValue = properties.getProperty("chat.server.port");
    if (portValue != null && !portValue.isBlank()) {
      try {
        port = Integer.parseInt(portValue.trim());
      } catch (NumberFormatException exception) {
        LOGGER.warning("Invalid chat.server.port in " + path + "; using " + DEFAULT_PORT);
      }
    }
    return new ClientConfiguration(host, port);
  }

  private record ClientConfiguration(String host, int port) {}
}
