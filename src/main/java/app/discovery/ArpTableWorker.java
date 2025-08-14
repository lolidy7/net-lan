package app.discovery;

import app.model.Device;
import app.model.Service;
import java.io.BufferedReader;
import java.io.FileReader;
import java.net.InetAddress;
import java.util.Collections;

public class ArpTableWorker implements Runnable {
    private final DeviceRegistry registry;
    private volatile boolean running = true;

    public ArpTableWorker(DeviceRegistry registry) {
        this.registry = registry;
    }

    public void stop() { running = false; }

    @Override
    public void run() {
        try (BufferedReader br = new BufferedReader(new FileReader("/proc/net/arp"))) {
            String line;
            while ((line = br.readLine()) != null && running) {
                if (line.startsWith("IP")) continue;
                String[] parts = line.split("\\s+");
                if (parts.length >= 4) {
                    String ip = parts[0];
                    String mac = parts[3];
                    try {
                        InetAddress addr = InetAddress.getByName(ip);
                        Device device = new Device(ip, Collections.singletonList(addr), mac);
                        device.addService(new Service("ARP", Service.Protocol.MDNS, "ARP Table Entry"));
                        registry.addOrUpdateDevice(device);
                        System.out.println("[DEBUG] ARP: Found " + ip + " MAC: " + mac); System.out.flush();
                    } catch (Exception ignored) {}
                }
            }
        } catch (Exception e) {
            System.out.println("[DEBUG] ARP: Error reading ARP table: " + e); System.out.flush();
        }
    }
}
