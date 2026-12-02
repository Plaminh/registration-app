package com.chat.user;

import com.chat.common.ui.ChatTheme;
import com.chat.user.network.SocketClient;
import com.chat.user.view.HomeFrame;
import com.formdev.flatlaf.FlatLightLaf;
import java.io.IOException;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

/** Entry point of the registration client. */
public final class UserApplication {
  private UserApplication() {}

  public static void main(String[] args) {
    FlatLightLaf.setup();
    ChatTheme.applyGlobalDefaults();
    SwingUtilities.invokeLater(
        () -> {
          SocketClient socketClient = new SocketClient();
          try {
            socketClient.connect();
          } catch (IOException exception) {
            // The dialog retries the connection when the user submits the form.
          }

          JFrame frame = new JFrame("Chat System - Registration");
          frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
          frame.setSize(480, 320);
          frame.setContentPane(new HomeFrame(socketClient));
          frame.setLocationRelativeTo(null);
          frame.setVisible(true);
        });
  }
}
