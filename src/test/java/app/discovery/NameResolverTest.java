package app.discovery;

import org.junit.jupiter.api.Test;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.concurrent.CompletableFuture;
import static org.junit.jupiter.api.Assertions.*;

public class NameResolverTest {
    @Test
    public void testPickBetterConfidence() {
        NameResolver.NameResult a = new NameResolver.NameResult("A", 80, "http", java.time.Instant.now(), "title=foo");
        NameResolver.NameResult b = new NameResolver.NameResult("B", 90, "ssdp", java.time.Instant.now(), "friendlyName=bar");
        NameResolver r = new NameResolver();
        NameResolver.NameResult best = r.pickBetter(a, b);
        assertEquals("B", best.name);
    }
    @Test
    public void testPickBetterReadability() {
        NameResolver.NameResult a = new NameResolver.NameResult("Router1234", 80, "http", java.time.Instant.now(), "title=Router1234");
        NameResolver.NameResult b = new NameResolver.NameResult("Router", 80, "http", java.time.Instant.now(), "title=Router");
        NameResolver r = new NameResolver();
        NameResolver.NameResult best = r.pickBetter(a, b);
        assertEquals("Router", best.name);
    }
    @Test
    public void testCancellation() throws Exception {
        NameResolver r = new NameResolver();
        NameResolver.CancellationToken token = () -> true;
        CompletableFuture<NameResolver.NameResult> fut = r.resolveAsync(InetAddress.getByName("127.0.0.1"), null, token);
        assertNull(fut.get());
    }
}
