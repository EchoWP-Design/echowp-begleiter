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

    /**
     * Kann diese Schnittstelle der eigene Hotspot sein? Jeder Hersteller nennt ihn anders (wlan1, ap0, swlan0, ap_br_wlan2 …),
     * deshalb wird nur ausgeschlossen, was sicher keiner ist: Mobilfunk, VPN, USB, Bluetooth und Interna.
     */
    static boolean hotspotName(String n) {
        return !n.matches("(lo|dummy|rmnet|r_rmnet|rev_rmnet|ccmni|cc2mni|pdp|seth|v4-|clat|tun|tap|ppp|ipsec|wg|rndis|usb|ncm|bt-|p2p|aware|ifb|sit|gre|ip6).*");
    }
}
