package app.discovery;

import app.model.Device;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DiscoveryManager {
    private final DeviceRegistry registry = new DeviceRegistry();
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private MdnsJmDNSWorker mdnsWorker;
    private SsdpWorker ssdpWorker;

    public DiscoveryManager() {
        mdnsWorker = new MdnsJmDNSWorker(registry);
        ssdpWorker = new SsdpWorker(registry);
    }

    public void start() {
        executor.submit(mdnsWorker);
        executor.submit(ssdpWorker);
    }

    public void stop() {
        mdnsWorker.stop();
        ssdpWorker.stop();
        executor.shutdownNow();
    }

    public DeviceRegistry getRegistry() {
        return registry;
    }
}
