// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "cert-spoof-eb9a0a": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.extension.locket.network;

@SuppressWarnings("unused")
public final class LocketCertSpoof {

    private LocketCertSpoof() {
    }

    public static byte[] sha1FromHex(String hex) {
        byte[] digest = new byte[20];
        for (int i = 0; i < digest.length; i++) {
            int high = Character.digit(hex.charAt(i * 2), 16);
            int low = Character.digit(hex.charAt(i * 2 + 1), 16);
            digest[i] = (byte) ((high << 4) | low);
        }
        return digest;
    }
}
