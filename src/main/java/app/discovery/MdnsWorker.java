package app.discovery;

import java.net.*;
import java.util.concurrent.*;

/**
 * Minimal mDNS worker using pure Java UDP multicast.
 * Discovers _services._dns-sd._udp.local and prints responses.
 */
public class MdnsWorker implements Runnable {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private volatile boolean running = false;
    private final InetAddress bindAddress;

    public MdnsWorker(InetAddress bindAddress) {
        this.bindAddress = bindAddress;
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
        try (DatagramSocket socket = new DatagramSocket(new InetSocketAddress(bindAddress, 0))) {
            socket.setSoTimeout(2000);
            byte[] query = buildMdnsQuery();
            DatagramPacket packet = new DatagramPacket(query, query.length,
                    InetAddress.getByName("224.0.0.251"), 5353);
            System.out.println("[DEBUG] mDNS: Probing 224.0.0.251:5353 from " + bindAddress.getHostAddress()); System.out.flush();
            socket.send(packet);
            byte[] buf = new byte[512];
            while (running) {
                DatagramPacket response = new DatagramPacket(buf, buf.length);
                try {
                    socket.receive(response);
                    System.out.println("[DEBUG] mDNS: Response from " + response.getAddress()); System.out.flush();
                    // TODO: Parse response for PTR/SRV/TXT records
                } catch (SocketTimeoutException e) {
                    System.out.println("[DEBUG] mDNS: Socket timeout waiting for response"); System.out.flush();
                } catch (Exception e) {
                    System.out.println("[DEBUG] mDNS: Error receiving response: " + e); System.out.flush();
                }
            }
        } catch (Exception e) {
            System.out.println("[DEBUG] mDNS: Fatal error: " + e); System.out.flush();
            e.printStackTrace();
        }
    }

    private byte[] buildMdnsQuery() {
        // Minimal DNS query for _services._dns-sd._udp.local
        // This is a placeholder; use a real DNS query builder for production
        return new byte[] {
            0, 0, // ID
            0x00, 0x00, // Flags
            0x00, 0x01, // QDCOUNT
            0x00, 0x00, // ANCOUNT
            0x00, 0x00, // NSCOUNT
            0x00, 0x00, // ARCOUNT
            9, '_', 's', 'e', 'r', 'v', 'i', 'c', 'e', 's',
            7, '_', 'd', 'n', 's', '-', 's', 'd',
            4, '_', 'u', 'd', 'p',
            5, 'l', 'o', 'c', 'a', 'l',
            0,
            0x00, 0x0c, // QTYPE PTR
            0x00, 0x01  // QCLASS IN
        };
    }
}
