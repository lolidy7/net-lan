package app.model;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class Device {
    private String name;
    private List<InetAddress> ipAddresses = new ArrayList<>();
    private String macAddress;
    private List<Service> services = new ArrayList<>();

    public Device(String name, List<InetAddress> ipAddresses, String macAddress) {
        this.name = name;
        if (ipAddresses != null) this.ipAddresses.addAll(ipAddresses);
        this.macAddress = macAddress;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public List<InetAddress> getIpAddresses() { return ipAddresses; }
    public void setIpAddresses(List<InetAddress> ipAddresses) {
        this.ipAddresses = ipAddresses;
    }

    public String getMacAddress() { return macAddress; }
    public void setMacAddress(String macAddress) { this.macAddress = macAddress; }

    public List<Service> getServices() { return services; }
    public void setServices(List<Service> services) { this.services = services; }

    public void addService(Service service) {
        this.services.add(service);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Device device = (Device) o;
        return Objects.equals(name, device.name) &&
                Objects.equals(ipAddresses, device.ipAddresses) &&
                Objects.equals(macAddress, device.macAddress);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, ipAddresses, macAddress);
    }
}
