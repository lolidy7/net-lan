package app.discovery;

import app.model.Device;
import app.model.Service;
import javax.jmdns.JmDNS;
import javax.jmdns.ServiceEvent;
import javax.jmdns.ServiceInfo;
import javax.jmdns.ServiceListener;
import java.io.IOException;
import java.net.InetAddress;

/**
 * mDNS discovery using JmDNS. Adds found devices to DeviceRegistry.
 */
public class MdnsJmDNSWorker implements Runnable {
    private final DeviceRegistry registry;
    private volatile boolean running = true;
    private JmDNS jmdns;

    public MdnsJmDNSWorker(DeviceRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void run() {
        try {
            jmdns = JmDNS.create(InetAddress.getLocalHost());
            jmdns.addServiceListener("_services._dns-sd._udp.local.", new ServiceListener() {
                @Override
                public void serviceAdded(ServiceEvent event) {
                    // Browse each discovered type
                    jmdns.requestServiceInfo(event.getType(), event.getName());
                }
                @Override
                public void serviceRemoved(ServiceEvent event) {}
                @Override
                public void serviceResolved(ServiceEvent event) {
                    ServiceInfo info = event.getInfo();
                    Device device = new Device(
                        info.getServer(),
                        java.util.Collections.singletonList(info.getInet4Addresses().length > 0 ? info.getInet4Addresses()[0] : null),
                        null
                    );
                    device.addService(new Service(
                        info.getType(),
                        Service.Protocol.MDNS,
                        info.getNiceTextString()
                    ));
                    registry.addOrUpdateDevice(device);
                }
            });
            while (running) {
                Thread.sleep(1000);
            }
        } catch (IOException | InterruptedException e) {
            e.printStackTrace();
        } finally {
            if (jmdns != null) {
                try { jmdns.close(); } catch (IOException ignored) {}
            }
        }
    }

    public void stop() {
        running = false;
    }
}
