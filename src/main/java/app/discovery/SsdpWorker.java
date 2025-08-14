package app.discovery;

import java.net.*;
import java.util.concurrent.*;

/**
 * Minimal SSDP worker using pure Java UDP multicast.
 * Sends M-SEARCH and prints responses.
 */
import app.model.Device;
import app.model.Service;
import java.util.Collections;

public class SsdpWorker implements Runnable {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private volatile boolean running = false;
    private final DeviceRegistry registry;

    public SsdpWorker(DeviceRegistry registry) {
        this.registry = registry;
    }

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
                    String resp = new String(response.getData(), 0, response.getLength());
                    // Minimal parse: get LOCATION and SERVER headers
                    String location = extractHeader(resp, "LOCATION");
                    String server = extractHeader(resp, "SERVER");
                    Device device = new Device(
                        response.getAddress().getHostAddress(),
                        Collections.singletonList(response.getAddress()),
                        null
                    );
                    device.addService(new Service(
                        "SSDP",
                        Service.Protocol.SSDP,
                        "LOCATION: " + location + ", SERVER: " + server
                    ));
                    registry.addOrUpdateDevice(device);
                } catch (SocketTimeoutException e) {
                    // Timeout, continue
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private String extractHeader(String response, String header) {
        for (String line : response.split("\r?\n")) {
            if (line.toUpperCase().startsWith(header + ":")) {
                return line.substring(header.length() + 1).trim();
            }
        }
        return null;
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
