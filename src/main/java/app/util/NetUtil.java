package app.util;

import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

public class NetUtil {
    public static class InterfaceInfo {
        public final String name;
        public final String displayName;
        public final String subnet;
        public final NetworkInterface netIf;
        public final InetAddress address;
        public InterfaceInfo(String name, String displayName, String subnet, NetworkInterface netIf, InetAddress address) {
            this.name = name;
            this.displayName = displayName;
            this.subnet = subnet;
            this.netIf = netIf;
            this.address = address;
        }
        @Override
        public String toString() {
            return displayName + " (" + subnet + ")";
        }
    }

    public static List<InterfaceInfo> getUsableInterfaces() {
        List<InterfaceInfo> result = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> nets = NetworkInterface.getNetworkInterfaces();
            while (nets.hasMoreElements()) {
                NetworkInterface netIf = nets.nextElement();
                if (!netIf.isUp() || netIf.isLoopback() || netIf.isVirtual()) continue;
                for (InterfaceAddress ia : netIf.getInterfaceAddresses()) {
                    InetAddress addr = ia.getAddress();
                    if (addr == null || addr.isLoopbackAddress() || addr.isLinkLocalAddress()) continue;
                    int prefix = ia.getNetworkPrefixLength();
                    String subnet = addr.getHostAddress() + "/" + prefix;
                    result.add(new InterfaceInfo(netIf.getName(), netIf.getDisplayName(), subnet, netIf, addr));
                }
            }
        } catch (Exception ignored) {}
        return result;
    }
}
