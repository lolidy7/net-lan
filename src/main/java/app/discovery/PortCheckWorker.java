package app.discovery;

import app.model.Device;
import app.model.Service;
import java.net.InetAddress;
import java.net.Socket;
import java.util.Collections;
import java.util.List;

public class PortCheckWorker implements Runnable {
    private final DeviceRegistry registry;
    private final List<InetAddress> targets;
    private final int[] ports = {80, 443, 554, 22};
    private volatile boolean running = true;

    public PortCheckWorker(DeviceRegistry registry, List<InetAddress> targets) {
        this.registry = registry;
        this.targets = targets;
    }

    public void stop() { running = false; }

    @Override
    public void run() {
        for (InetAddress addr : targets) {
            if (!running) break;
            String ip = addr.getHostAddress();
            for (int port : ports) {
                try (Socket socket = new Socket()) {
                    socket.connect(new java.net.InetSocketAddress(addr, port), 200);
                    Device device = new Device(ip, Collections.singletonList(addr), null);
                    device.addService(new Service("Port " + port, Service.Protocol.MDNS, "TCP port open"));
                    registry.addOrUpdateDevice(device);
                    System.out.println("[DEBUG] PortCheck: " + ip + ":" + port + " open"); System.out.flush();
                } catch (Exception ignored) {}
            }
        }
    }
}
