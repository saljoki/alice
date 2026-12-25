package app.alice.identity.internal;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.HexFormat;

/** What counts as one client for rate limits. */
final class ClientNetwork {

    private ClientNetwork() {
    }

    /**
     * An IPv4 address, or the first 64 bits of an IPv6 address, because one connection usually has all the rest. Behind a
     * proxy, the address is what a header says. Everyone whose header makes no sense shares one limit.
     */
    static String of(String ipAddress) {
        InetAddress address;
        try {
            address = InetAddress.ofLiteral(ipAddress);
        } catch (IllegalArgumentException e) {
            return "unknown";
        }
        if (address instanceof Inet6Address) {
            return HexFormat.of().formatHex(Arrays.copyOf(address.getAddress(), 8));
        }
        return address.getHostAddress();
    }
}
