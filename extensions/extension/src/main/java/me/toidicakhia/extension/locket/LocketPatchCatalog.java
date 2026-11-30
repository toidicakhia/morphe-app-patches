package me.toidicakhia.extension.locket;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Names and descriptions shown in the Extra menu's read-only patch list. */
public final class LocketPatchCatalog {

    private static final List<Patch> PATCHES = Collections.unmodifiableList(Arrays.asList(
            new Patch(
                    "Unlock Locket Gold",
                    "Treats the signed-in account as a Gold subscriber. Client-side only: "
                            + "features validated by Locket's servers still need a real subscription."
            ),
            new Patch(
                    "Spoof Firebase signing certificate",
                    "Sends Locket's original signing-certificate SHA-1 to Firebase after the app is repackaged."
            ),
            new Patch(
                    "Keep Gold badge toggle state local",
                    "Stores the Gold badge on/off position in Locket's local MMKV state instead of Locket's servers."
            ),
            new Patch(
                    "Bypass SSL pinning",
                    "Debug-only: trusts user certificates and skips OkHttp certificate pinning."
            )
    ));

    private LocketPatchCatalog() {
    }

    public static List<Patch> all() {
        return PATCHES;
    }

    public static final class Patch {

        public final String name;
        public final String description;

        Patch(String name, String description) {
            this.name = name;
            this.description = description;
        }
    }
}
