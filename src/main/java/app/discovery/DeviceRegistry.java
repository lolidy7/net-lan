package app.discovery;

import app.model.Device;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Central registry for discovered devices.
 */
public class DeviceRegistry {
    private final Map<String, Device> devices = new ConcurrentHashMap<>();

    private DiscoveryManager discoveryManager;

    public void setDiscoveryManager(DiscoveryManager mgr) {
        this.discoveryManager = mgr;
    }

    public void addOrUpdateDevice(Device device) {
        // Use IP or MAC as key if available, else name
        String key = device.getMacAddress() != null ? device.getMacAddress() :
                (!device.getIpAddresses().isEmpty() ? device.getIpAddresses().get(0).getHostAddress() : device.getName());
        devices.put(key, device);
        if (discoveryManager != null) {
            java.net.NetworkInterface nic = null;
            try {
                if (!device.getIpAddresses().isEmpty())
                    nic = java.net.NetworkInterface.getByInetAddress(device.getIpAddresses().get(0));
            } catch (Exception ignored) {}
            discoveryManager.onDeviceSeen(device, nic);
        }
    }

    public Collection<Device> getDevices() {
        return devices.values();
    }

    public void clear() {
        devices.clear();
    }
}
