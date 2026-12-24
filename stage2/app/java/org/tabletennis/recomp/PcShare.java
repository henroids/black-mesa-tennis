package org.tabletennis.recomp;

import java.io.IOException;
import java.io.InputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

/** The owner's PC on the same Wi-Fi, for updates and logs, while its window is open (tools/home-share.ps1).
 *  From Fisticuffs; the port, the messages and that script are the same in all three projects. */
final class PcShare {
    private static final int PORT = 28654;
    private static final String PROJECT = "black-mesa-tennis";
    private static final byte[] QUESTION =
            ("update? " + PROJECT).getBytes(StandardCharsets.US_ASCII);
    private static final int TRIES = 3;
    private static final int WAIT_MS = 600;

    /** What the PC says about its update: update.json, or {} when it has none. */
    final String answer;
    private final InetAddress address;

    private PcShare(InetAddress address, String answer) {
        this.address = address;
        this.answer = answer;
    }

    /** Asks everybody on the Wi-Fi. Null when no PC answers. */
    static PcShare find() {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setBroadcast(true);
            socket.setSoTimeout(WAIT_MS);
            DatagramPacket answer = new DatagramPacket(new byte[4096], 4096);
            for (int i = 0; i < TRIES; i++) {
                ask(socket);
                try {
                    socket.receive(answer);
                    return new PcShare(answer.getAddress(), new String(answer.getData(), 0,
                            answer.getLength(), StandardCharsets.UTF_8));
                } catch (SocketTimeoutException e) {
                    // Wi-Fi loses such packets now and then: ask again.
                }
            }
        } catch (IOException e) {
            // No network.
        }
        return null;
    }

    private static void ask(DatagramSocket socket) throws IOException {
        for (NetworkInterface network : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!network.isUp() || network.isLoopback()) {
                continue;
            }
            for (InterfaceAddress own : network.getInterfaceAddresses()) {
                if (own.getBroadcast() == null) {
                    continue;
                }
                try {
                    socket.send(new DatagramPacket(QUESTION, QUESTION.length,
                            own.getBroadcast(), PORT));
                } catch (IOException e) {
                    // This network doesn't allow it; the next one may.
                }
            }
        }
    }

    /** The APK. Closing the stream closes the connection. */
    InputStream open() throws IOException {
        Socket socket = connect("get " + PROJECT);
        return socket.getInputStream();
    }

    /** Puts a log in the project's folder on the PC. */
    void sendLog(String name, byte[] zip) throws IOException {
        try (Socket socket = connect("log " + PROJECT + " " + name)) {
            socket.getOutputStream().write(zip);
            socket.shutdownOutput();
            if (socket.getInputStream().read() != 'o') {
                throw new IOException("the PC did not save them.");
            }
        }
    }

    private Socket connect(String request) throws IOException {
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(address, PORT), 10_000);
            socket.setSoTimeout(30_000);
            socket.getOutputStream().write((request + "\n").getBytes(StandardCharsets.US_ASCII));
            return socket;
        } catch (IOException e) {
            socket.close();
            throw e;
        }
    }
}
