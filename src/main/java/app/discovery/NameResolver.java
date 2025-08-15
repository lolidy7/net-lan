package app.discovery;

import java.net.InetAddress;
import java.net.NetworkInterface;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.*;
import java.util.function.BiConsumer;

public class NameResolver {
    public static class NameResult {
        public final String name;
        public final int confidence;
        public final String source;
        public final Instant timestamp;
        public final String evidence;
        public NameResult(String name, int confidence, String source, Instant timestamp) {
            this(name, confidence, source, timestamp, null);
        }
        public NameResult(String name, int confidence, String source, Instant timestamp, String evidence) {
            this.name = name;
            this.confidence = confidence;
            this.source = source;
            this.timestamp = timestamp;
            this.evidence = evidence;
        }
    }

    public interface CancellationToken {
        boolean isCancelled();
    }

    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private final Map<String, NameResult> positiveCache = new ConcurrentHashMap<>();
    private final Map<String, Instant> negativeCache = new ConcurrentHashMap<>();
    private BiConsumer<InetAddress, NameResult> onNameUpdated;
    private final long POSITIVE_TTL = 30 * 60; // seconds
    private final long NEGATIVE_COOLDOWN = 60; // seconds

    public void setOnNameUpdated(BiConsumer<InetAddress, NameResult> hook) {
        this.onNameUpdated = hook;
    }

    public void warmUp() {}

    public void shutdown() {
        pool.shutdownNow();
    }

    public CompletableFuture<NameResult> resolveAsync(InetAddress ip, NetworkInterface nic, CancellationToken ct) {
        String key = ip.getHostAddress();
        System.out.println("[NAME] " + key + " queued");
        NameResult cached = positiveCache.get(key);
        if (cached != null && Instant.now().minusSeconds(POSITIVE_TTL).isBefore(cached.timestamp)) {
            return CompletableFuture.completedFuture(cached);
        }
        Instant lastNeg = negativeCache.get(key);
        if (lastNeg != null && Instant.now().minusSeconds(NEGATIVE_COOLDOWN).isBefore(lastNeg)) {
            return CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.supplyAsync(() -> {
            if (ct != null && ct.isCancelled()) return null;
            System.out.println("[NAME] " + key + " resolving...");
            NameResult best = null;
            // 1. Reverse DNS
            NameResult rdns = tryReverseDns(ip, 300);
            if (rdns != null) {
                System.out.println("[NAME] " + key + " rdns: " + (rdns.evidence != null ? rdns.evidence : rdns.name));
                best = rdns;
            }
            // 2. mDNS (stub)
            NameResult mdns = tryMdns(ip, nic, 400);
            if (mdns != null) {
                System.out.println("[NAME] " + key + " mdns: " + (mdns.evidence != null ? mdns.evidence : mdns.name));
                if (best == null || mdns.confidence > best.confidence) best = mdns;
            }
            // 3. SSDP (stub)
            NameResult ssdp = trySsdp(ip, 800);
            if (ssdp != null) {
                System.out.println("[NAME] " + key + " ssdp: " + (ssdp.evidence != null ? ssdp.evidence : ssdp.name));
                if (best == null || ssdp.confidence > best.confidence) best = ssdp;
            }
            // 4. HTTP title (80/443)
            NameResult http80 = tryHttp(ip, 400);
            if (http80 != null) {
                System.out.println("[NAME] " + key + " http80: " + (http80.evidence != null ? http80.evidence : http80.name));
                if (best == null || http80.confidence > best.confidence) best = http80;
            }
            // Optionally try HTTPS (443)
            NameResult http443 = null;
            try {
                java.net.Socket socket = new java.net.Socket();
                socket.connect(new java.net.InetSocketAddress(ip, 443), 400);
                java.io.OutputStream out = socket.getOutputStream();
                java.io.InputStream in = socket.getInputStream();
                out.write("GET / HTTP/1.1\r\nHost: ".getBytes());
                out.write(ip.getHostAddress().getBytes());
                out.write("\r\nConnection: close\r\n\r\n".getBytes());
                out.flush();
                byte[] buf = new byte[2048];
                int len = in.read(buf);
                String html = len > 0 ? new String(buf, 0, len) : "";
                socket.close();
                String title = app.util.HttpUtil.parseTitle(html);
                if (title != null && !app.util.HttpUtil.isGenericTitle(title)) {
                    http443 = new NameResult(title, 60, "http443", Instant.now(), "http443: title=\"" + title + "\"");
                    System.out.println("[NAME] " + key + " http443: http443: title=\"" + title + "\"");
                    if (best == null || http443.confidence > best.confidence) best = http443;
                }
            } catch (Exception ignored) {}
            // Log all candidates
            if (best != null) {
                System.out.println("[NAME] " + key + " best=\"" + best.name + "\" source=" + best.source + " confidence=" + (isHigh(best) ? "high" : "low"));
                return cacheAndNotify(ip, best);
            } else {
                System.out.println("[NAME] " + key + " best=\"Unknown\"");
                return cacheAndNotify(ip, new NameResult("Unknown", 0, "none", Instant.now(), "none"));
            }
        }, pool);
    }

    private void logStep(InetAddress ip, String step) {
        System.out.println("[NameResolver] " + ip.getHostAddress() + " step: " + step);
        System.out.flush();
    }

    boolean isHigh(NameResult r) { return r != null && r.confidence >= 90; }
    NameResult pickBetter(NameResult a, NameResult b) {
        if (a == null) return b;
        if (b == null) return a;
        if (b.confidence > a.confidence) return b;
        if (a.confidence > b.confidence) return a;
        // Tie-break: prefer shorter name, then more readable, then a
        if (b.name != null && a.name != null) {
            if (b.name.length() < a.name.length()) return b;
            if (a.name.length() < b.name.length()) return a;
            int aScore = readabilityScore(a.name);
            int bScore = readabilityScore(b.name);
            if (bScore > aScore) return b;
            if (aScore > bScore) return a;
        }
        return a;
    }

    int readabilityScore(String s) {
        if (s == null) return 0;
        int score = 0;
        for (char c : s.toCharArray()) {
            if (Character.isLetterOrDigit(c) || c == ' ' || c == '-' || c == '_') score++;
        }
        return score;
    }
    private NameResult cacheAndNotify(InetAddress ip, NameResult r) {
        String key = ip.getHostAddress();
        positiveCache.put(key, r);
        if (onNameUpdated != null) onNameUpdated.accept(ip, r);
        return r;
    }

    // --- Pipeline step stubs ---
    private NameResult tryMdns(InetAddress ip, NetworkInterface nic, int timeoutMs) {
    // TODO: Implement mDNS association (stub)
    // If you have JmDNS or similar, query for hostnames/services here.
    // For now, return null.
    return null;
    }
    private NameResult trySsdp(InetAddress ip, int timeoutMs) {
    // TODO: Implement SSDP unicast (stub)
    // For now, return null.
    return null;
    }
    private NameResult tryReverseDns(InetAddress ip, int timeoutMs) {
        try {
            String host = ip.getHostName();
            if (host != null && !host.equals(ip.getHostAddress()) && !host.matches(".*(in-addr|localhost|localdomain|local|home|gateway|router|dhcp|dynamic|static|unknown|invalid|example).*")) {
                return new NameResult(host, 70, "rdns", Instant.now(), "rdns: host=" + host);
            }
        } catch (Exception ignored) {}
        return null;
    }
    private NameResult tryNetBios(InetAddress ip, int timeoutMs) {
    // TODO: Implement NetBIOS Node Status (stub)
    // If you have jcifs-ng or similar, query NetBIOS name here.
    // For now, return null.
    return null;
    }
    private NameResult tryHttp(InetAddress ip, int timeoutMs) {
        // Try HTTP title fetch on port 80
        try {
            java.net.Socket socket = new java.net.Socket();
            socket.connect(new java.net.InetSocketAddress(ip, 80), timeoutMs);
            java.io.OutputStream out = socket.getOutputStream();
            java.io.InputStream in = socket.getInputStream();
            out.write("GET / HTTP/1.1\r\nHost: ".getBytes());
            out.write(ip.getHostAddress().getBytes());
            out.write("\r\nConnection: close\r\n\r\n".getBytes());
            out.flush();
            byte[] buf = new byte[2048];
            int len = in.read(buf);
            String html = len > 0 ? new String(buf, 0, len) : "";
            socket.close();
            String title = app.util.HttpUtil.parseTitle(html);
            if (title != null && !app.util.HttpUtil.isGenericTitle(title)) {
                return new NameResult(title, 60, "http", Instant.now(), "http: title=\"" + title + "\"");
            }
        } catch (Exception ignored) {}
        return null;
    }
    private NameResult tryTls(InetAddress ip, int timeoutMs) {
    // TODO: Implement TLS CN (stub)
    // For now, return null.
    return null;
    }
    private NameResult tryRtsp(InetAddress ip, int timeoutMs) {
    // TODO: Implement RTSP OPTIONS (stub)
    // For now, return null.
    return null;
    }
    private NameResult tryMacOui(InetAddress ip, int timeoutMs) {
    // TODO: Implement MAC OUI lookup (stub)
    // For now, return null.
    return null;
    }
}
