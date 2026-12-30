// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

import android.content.Context;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * One release of a device's system: what is downloaded of it, and where its root is. Every
 * device has one, the iPhone also iOS 18. A device's first firmware is its main one, whose
 * key is the model alone. tools/fwprep/install.go lists the same ones by the same keys.
 *
 * <p>The iPhone's iOS 27 uses files/ itself. Everything else has a directory under it. The app
 * runs one firmware at a time (Device.select).
 */
final class Firmware {
    /** The iPhone's iOS 18, beside iOS 27: the app's name for it, fwprep's too. */
    static final String PHONE_18 = "iPhone14,7-18.6.2";

    /** As fwprep's `-device` and files/device take it: the model, then the release of an older one. */
    final String key;
    final String version, build;
    private final String subdirectory;  // of files/, or null for files/ itself
    final String ipswUrl;
    final long ipswSize;
    /** The IPSW's members the app downloads, the device tree first, with their sizes in the archive. */
    final String[] members;
    final long[] sizes;
    /**
     * FirmwareInstall's weights in step order (system, cryptex, cache, registry, data).
     * The cryptex estimate uses the phone's bytes written, excluding dyld symbols and atlas.
     * Unpacking now includes rebasing. Only the final patches remain in the cache step.
     */
    final long[] installWeights;
    /** Free storage the whole installation needs (Setup.storageNeededWhole). */
    final long storageNeeded;
    /** Whose firmware this is. Device sets it as it is made. */
    Device device;

    Firmware(String key, String version, String build, String subdirectory, String ipswUrl, long ipswSize,
             String[] members, long[] sizes, long[] installWeights, long storageNeeded) {
        this.key = key;
        this.version = version;
        this.build = build;
        this.subdirectory = subdirectory;
        this.ipswUrl = ipswUrl;
        this.ipswSize = ipswSize;
        this.members = members;
        this.sizes = sizes;
        this.installWeights = installWeights;
        this.storageNeeded = storageNeeded;
    }

    /** Whether this is the device's main firmware, not an older release beside it. */
    boolean main() {
        return key.equals(device.model);
    }

    /** What is downloaded, in all. */
    long downloadTotal() {
        long n = 0;
        for (long s : sizes) n += s;
        return n;
    }

    /** The device tree's file name (the download keeps the base name). */
    String deviceTree() {
        if (device.ota()) return "DeviceTree.j255ap.im4p";
        return members[0].substring(members[0].lastIndexOf('/') + 1);
    }

    /** The App cryptex member name in the IPSW, or null when the firmware has none. */
    String appCryptex() {
        for (String m : members) if (m.endsWith(".dmg")) return m;
        return null;
    }

    private File path(Context c) {
        return subdirectory == null ? c.getFilesDir() : new File(c.getFilesDir(), subdirectory);
    }

    /** Where this firmware's root, download and logs are. */
    File home(Context c) {
        File d = path(c);
        if (subdirectory != null) d.mkdirs();
        return d;
    }

    /** Whether this firmware is installed (Kernel.hasFirmware, for any firmware; makes no directory). */
    boolean installed(Context c) {
        return new File(path(c), "root/sbin/launchd").exists();
    }

    /**
     * The build the installed root says it is (ProductBuildVersion in its SystemVersion.plist),
     * which an imported or older root can have apart from {@link #build}; null when unknown.
     */
    String installedBuild(Context c) {
        File plist = new File(path(c), "root/System/Library/CoreServices/SystemVersion.plist");
        try {
            String xml = new String(java.nio.file.Files.readAllBytes(plist.toPath()), java.nio.charset.StandardCharsets.UTF_8);
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("<key>ProductBuildVersion</key>\\s*<string>([^<]+)</string>").matcher(xml);
            return m.find() ? m.group(1).trim() : null;
        } catch (java.io.IOException | RuntimeException e) {
            return null;
        }
    }

    /** The system and its release, as "iOS 18.6.2". */
    String title() {
        return device.system + " " + version;
    }

    /** Every firmware, in the order the guide and Settings list them (Device.listed). */
    static List<Firmware> listed() {
        List<Firmware> all = new ArrayList<>();
        for (Device d : Device.listed()) java.util.Collections.addAll(all, d.firmwares);
        return all;
    }

    /** The firmware the app is now. */
    static Firmware current(Context c) {
        return Device.current(c).firmware(c);
    }

    /** The one with this key, or null. */
    static Firmware named(String key) {
        for (Device d : Device.values())
            for (Firmware f : d.firmwares) if (f.key.equals(key)) return f;
        return null;
    }

    /** What to add to a preference about this firmware's root: nothing for a device's main one. */
    String suffix() {
        return main() ? "" : "-" + version;
    }
}
