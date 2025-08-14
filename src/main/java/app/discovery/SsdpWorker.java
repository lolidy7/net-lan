package app.discovery;

import java.net.*;
import java.util.concurrent.*;

/**
 * Minimal SSDP worker using pure Java UDP multicast.
 * Sends M-SEARCH and prints responses.
 */
public class SsdpWorker implements Runnable {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private volatile boolean running = false;

    public void start() {
        running = true;
        executor.submit(this);
    }

    public void stop() {
        running = false;
        executor.shutdownNow();
    }

    @Override
    public void run() {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setSoTimeout(2000);
            byte[] query = buildSsdpQuery();
            DatagramPacket packet = new DatagramPacket(query, query.length,
                    InetAddress.getByName("239.255.255.250"), 1900);
            socket.send(packet);
            byte[] buf = new byte[1024];
            while (running) {
                DatagramPacket response = new DatagramPacket(buf, buf.length);
                try {
                    socket.receive(response);
                    System.out.println("SSDP response from " + response.getAddress());
                    // TODO: Parse response headers (LOCATION, ST, USN, SERVER)
                } catch (SocketTimeoutException e) {
                    // Timeout, continue
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private byte[] buildSsdpQuery() {
        String msearch = "M-SEARCH * HTTP/1.1\r\n" +
                "HOST: 239.255.255.250:1900\r\n" +
                "MAN: \"ssdp:discover\"\r\n" +
                "MX: 1\r\n" +
                "ST: ssdp:all\r\n" +
                "\r\n";
        return msearch.getBytes();
    }
}
