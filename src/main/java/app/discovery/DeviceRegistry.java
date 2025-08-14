package app.discovery;

import app.model.Device;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Central registry for discovered devices.
 */
public class DeviceRegistry {
    private final Map<String, Device> devices = new ConcurrentHashMap<>();

    public void addOrUpdateDevice(Device device) {
        // Use IP or MAC as key if available, else name
        String key = device.getMacAddress() != null ? device.getMacAddress() :
                (!device.getIpAddresses().isEmpty() ? device.getIpAddresses().get(0).getHostAddress() : device.getName());
        devices.put(key, device);
    }

    public Collection<Device> getDevices() {
        return devices.values();
    }

    public void clear() {
        devices.clear();
    }
}
