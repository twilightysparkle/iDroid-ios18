// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

import java.io.File;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Device test for the firmwares and the choice of one. Run with app_process and the panel classes. */
public final class FirmwareTest {
    private static File files;

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    private static void table() {
        Set<String> keys = new HashSet<>(), homes = new HashSet<>();
        android.content.Context c = context();
        for (Device d : Device.values()) {
            check(d.firmwares[0].main() && d.firmwares[0].key.equals(d.model), d + "'s main firmware");
            for (Firmware f : d.firmwares) {
                check(f.device == d, f.key + "'s device");
                check(keys.add(f.key), "key twice: " + f.key);
                check(homes.add(f.home(c).getPath()), "directory twice: " + f.home(c));
                check(f.members.length == f.sizes.length, f.key + "'s sizes");
                check(f.main() == f.suffix().isEmpty(), f.key + "'s suffix");
                check(f.ipswUrl.contains(f.build) || d.ota() || d == Device.VISION, f.key + "'s URL");
                check(Firmware.named(f.key) == f, f.key + " by name");
            }
        }
        List<Firmware> listed = Firmware.listed();
        check(listed.size() == keys.size() && listed.get(0) == Device.PHONE.firmwares[0], "listed");
        check(Firmware.named("iPhone14,7-17.0") == null, "an unknown firmware");
    }

    private static void choice() throws Exception {
        android.content.Context c = context();
        File file = new File(files, "device");
        Firmware now = Device.PHONE.firmwares[0], old = Firmware.named(Firmware.PHONE_18);
        check(Device.current(c) == Device.PHONE && Firmware.current(c) == now, "no choice made");
        check(Kernel.home(c).equals(files), "iOS 27's directory");

        Device.select(c, old);
        check(Firmware.PHONE_18.equals(new String(Files.readAllBytes(file.toPath()))), "iOS 18's choice is kept");
        check(Device.current(c) == Device.PHONE && Firmware.current(c) == old, "iOS 18 is the phone's");
        check(Kernel.home(c).equals(new File(files, "ios18")), "iOS 18's directory");
        // The phone's iOS 27 may be installed at the same time, and says nothing about iOS 18.
        File launchd = new File(files, "root/sbin/launchd");
        check(launchd.getParentFile().mkdirs() && launchd.createNewFile(), "iOS 27's root");
        check(now.installed(c) && !old.installed(c) && !Kernel.hasFirmware(c), "installed firmwares");
        File watch = new File(files, "watch/root/sbin/launchd");
        check(watch.getParentFile().mkdirs() && watch.createNewFile(), "the watch's root");
        check(!WatchActivity.available(c), "no companion watch on iOS 18");

        Device.select(c, Device.PAD.firmwares[0]);
        check(Device.current(c) == Device.PAD && Device.PHONE.firmware(c) == now, "the phone beside another device");
        Device.select(c, now);
        check(!file.exists() && Firmware.current(c) == now && Kernel.hasFirmware(c), "iOS 27 again");
        check(WatchActivity.available(c), "the companion watch on iOS 27");
    }

    private static android.content.Context context() {
        return new android.content.ContextWrapper(null) {
            @Override public File getFilesDir() { return files; }
        };
    }

    public static void main(String[] args) throws Exception {
        files = Files.createTempDirectory(new File(args[0]).toPath(), "firmware").toFile();
        try {
            table();
            choice();
        } finally {
            FirmwareInstall.deleteTree(files);
        }
        System.out.println("FirmwareTest passed");
    }
}
