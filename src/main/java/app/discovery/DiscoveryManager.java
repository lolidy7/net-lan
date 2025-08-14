package app.discovery;

import app.model.Device;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.List;
import java.util.stream.Collectors;

public class DiscoveryManager {
    private final DeviceRegistry registry = new DeviceRegistry();
    private ExecutorService executor = Executors.newCachedThreadPool();
    private MdnsWorker mdnsWorker;
    private SsdpWorker ssdpWorker;
    private PingSweepWorker pingSweepWorker;
    private ArpTableWorker arpTableWorker;
    private PortCheckWorker portCheckWorker;

    public DiscoveryManager() {
        this(new MdnsWorker(null));
    }

    public DiscoveryManager(MdnsWorker mdnsWorker) {
        this.mdnsWorker = mdnsWorker;
        this.ssdpWorker = new SsdpWorker(registry);
    }

    public void setMdnsWorker(MdnsWorker mdnsWorker) {
        this.mdnsWorker = mdnsWorker;
    }

    public void start(String subnet, int prefix) {
        if (executor.isShutdown() || executor.isTerminated()) {
            executor = Executors.newCachedThreadPool();
        }
        executor.submit(mdnsWorker);
        executor.submit(ssdpWorker);
        pingSweepWorker = new PingSweepWorker(registry, subnet, prefix);
        executor.submit(pingSweepWorker);
        arpTableWorker = new ArpTableWorker(registry);
        executor.submit(arpTableWorker);
        // For port check, gather all IPs in subnet
        List<java.net.InetAddress> ips = new java.util.ArrayList<>();
        String[] parts = subnet.split("\\.");
        int base = (Integer.parseInt(parts[0]) << 24) | (Integer.parseInt(parts[1]) << 16) | (Integer.parseInt(parts[2]) << 8);
        int hosts = (1 << (32 - prefix)) - 2;
        for (int i = 1; i < hosts; i++) {
            int ip = base | i;
            String ipStr = String.format("%d.%d.%d.%d", (ip >> 24) & 0xFF, (ip >> 16) & 0xFF, (ip >> 8) & 0xFF, ip & 0xFF);
            try { ips.add(java.net.InetAddress.getByName(ipStr)); } catch (Exception ignored) {}
        }
        portCheckWorker = new PortCheckWorker(registry, ips);
        executor.submit(portCheckWorker);
    }

    public void stop() {
        mdnsWorker.stop();
        ssdpWorker.stop();
        if (pingSweepWorker != null) pingSweepWorker.stop();
        if (arpTableWorker != null) arpTableWorker.stop();
        if (portCheckWorker != null) portCheckWorker.stop();
        executor.shutdownNow();
    }

    public DeviceRegistry getRegistry() {
        return registry;
    }
}
