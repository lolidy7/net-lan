package app.discovery;

import app.model.Device;
import app.model.Service;
import java.net.InetAddress;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class PingSweepWorker implements Runnable {
    private final DeviceRegistry registry;
    private final String subnet;
    private final int prefix;
    private volatile boolean running = true;
    private final ExecutorService executor = Executors.newFixedThreadPool(32);

    public PingSweepWorker(DeviceRegistry registry, String subnet, int prefix) {
        this.registry = registry;
        this.subnet = subnet;
        this.prefix = prefix;
    }

    public void stop() { running = false; executor.shutdownNow(); }

    @Override
    public void run() {
        String[] parts = subnet.split("\\.");
        int base = (Integer.parseInt(parts[0]) << 24) | (Integer.parseInt(parts[1]) << 16) | (Integer.parseInt(parts[2]) << 8);
        int hosts = (1 << (32 - prefix)) - 2; // skip .0 and .255
        for (int i = 1; i < hosts; i++) {
            if (!running) break;
            int ip = base | i;
            String ipStr = String.format("%d.%d.%d.%d", (ip >> 24) & 0xFF, (ip >> 16) & 0xFF, (ip >> 8) & 0xFF, ip & 0xFF);
            executor.submit(() -> {
                try {
                    InetAddress addr = InetAddress.getByName(ipStr);
                    if (addr.isReachable(500)) {
                        System.out.println("[DEBUG] PingSweep: Host reachable: " + ipStr); System.out.flush();
                        Device device = new Device(ipStr, Collections.singletonList(addr), null);
                        device.addService(new Service("Ping", Service.Protocol.MDNS, "ICMP Echo Reply"));
                        registry.addOrUpdateDevice(device);
                    }
                } catch (Exception ignored) {}
            });
        }
    }
}
