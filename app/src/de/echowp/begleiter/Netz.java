package de.echowp.begleiter;

import java.net.InetAddress;
import java.net.UnknownHostException;

/** Rechnen mit Adressen im Heimnetz und Erkennen des eigenen Hotspots. Ohne Android-Klassen, damit testbar. */
final class Netz {
    private Netz() { }

    static boolean gleiches(InetAddress a, InetAddress b, int praefix) {
        byte[] x = a.getAddress(), y = b.getAddress();
        if (x.length != y.length) return false;
        for (int i = 0; i < praefix; i++) {
            int bit = 0x80 >> (i % 8);
            if ((x[i / 8] & bit) != (y[i / 8] & bit)) return false;
        }
        return true;
    }

    static InetAddress rundruf(InetAddress eigene, int praefix) throws UnknownHostException {
        byte[] b = eigene.getAddress();
        for (int i = praefix; i < 32; i++) b[i / 8] |= (byte) (0x80 >> (i % 8));
        return InetAddress.getByAddress(b);
    }

    /** Namen, die Android für den Hotspot vergibt. Mobilfunk, VPN und USB heißen anders (rmnet, tun, rndis). */
    static boolean hotspotName(String n) {
        return n.matches("(wlan|swlan|wlan_ap|ap|softap|wifi_br|ap_br_wlan|ap_br_swlan)\\d*");
    }
}
