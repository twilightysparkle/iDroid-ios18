// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

import android.content.Context;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Each device has its own firmware (Firmware), the iPhone two: iOS 27 and iOS 18.
 * tools/fwprep/install.go lists the downloadable ones. The iPhone's iOS 27 uses files/ itself,
 * its iOS 18 files/ios18/. Apple Watch, iPad, Mac, Apple TV, HomeView and Vision Pro use
 * files/watch/, files/pad/, files/mac/, files/tv/, files/homeview/ and files/vision/. The welcome screen or
 * Settings selects one firmware at a time and records its key in files/device, absent for the
 * phone's iOS 27.
 */
enum Device {
    PHONE("iPhone14,7", "iPhone 14", "iPhone", "iOS", 1170f / 2532f, 1170,
            new Firmware("iPhone14,7", "27.2.1", "24B156", null,
            "https://updates.cdn-apple.com/2026FallFCS/c88fcdd7-5c0b-4f57-81f3-42fc081327fc/"
                    + "iPhone14,7_27.2.1_24B156_Restore.ipsw",
            11435790353L,
            new String[] {
                    "Firmware/all_flash/DeviceTree.d27ap.im4p",
                    "141-08824-252.dmg",
                    "141-09773-235.dmg.aea",
                    "141-10327-223.dmg.aea"
            },
            // The App cryptex (141-08824-252.dmg) inflates to 16777216 bytes.
            new long[] {51588L, 8965061L, 2415919104L, 8388608000L},
            new long[] {14_487_942_246L, 6_388_701_698L, 10_000_000L, 10_000_000L, 300_000_000L},
            50_000_000_000L),
            // iOS 18.6.2, beside iOS 27. The App cryptex inflates to 16777216 bytes here too.
            new Firmware(Firmware.PHONE_18, "18.6.2", "22G100", "ios18",
            "https://updates.cdn-apple.com/2025SummerFCS/fullrestores/093-20981/FB2735B0-A2A2-43AB-8483-331E776BF71F/"
                    + "iPhone14,7_18.6.2_22G100_Restore.ipsw",
            9178153651L,
            new String[] {
                    "Firmware/all_flash/DeviceTree.d27ap.im4p",
                    "043-18958-102.dmg",
                    "043-19195-102.dmg.aea",
                    "043-19442-102.dmg.aea"
            },
            new long[] {50882L, 8216807L, 1677721600L, 6979321856L},
            new long[] {11_806_130_832L, 4_349_217_195L, 10_000_000L, 10_000_000L, 300_000_000L},
            40_000_000_000L)),
    /** Vision Pro (N301AP). The single guest display is a 2x landscape viewport. */
    VISION("RealityDevice14,1", "Apple Vision Pro", "Apple Vision Pro", "visionOS", 16f / 9f, 1920,
            new Firmware("RealityDevice14,1", "27.2.1", "24N124", "vision",
            "https://updates.cdn-apple.com/2026FallFCS/6dde6100-c105-462d-81cc-99bdbd84de8b/"
                    + "Apple_Vision_Pro_27.2.1_24N124_Restore.ipsw",
            13021336589L,
            new String[] {"Firmware/all_flash/DeviceTree.n301ap.im4p", "141-17569-169.dmg.aea"},
            // ZIP sizes. fwprep checks the inflated tree (47079 bytes).
            new long[] {47094L, 12348030976L},
            // fwprep's System byte count on the N301AP customer image. Space
            // also covers the download, filesystem overhead and first boot.
            new long[] {20_858_159_603L, 0L, 10_000_000L, 10_000_000L, 300_000_000L},
            45_000_000_000L)),
    /** Apple Watch Series 9, 41 mm. Its firmware has no OS cryptex: the shared cache is on the System volume. */
    WATCH("Watch7,1", "Apple Watch Series 9", "Apple Watch", "watchOS", 352f / 430f, 352,
            new Firmware("Watch7,1", "27.2", "24S118", "watch",
            "https://updates.cdn-apple.com/2026FallFCS/fullrestores/142-48899/8300757E-0764-4393-ACB8-F3B486BF7D19/"
                    + "Watch7,1_27.2_24S118_Restore.ipsw",
            5578255034L,
            new String[] {"Firmware/all_flash/DeviceTree.n207sap.im4p", "141-08453-168.dmg.aea"},
            new long[] {39628L, 5033164800L},
            new long[] {11_201_016_522L, 0L, 10_000_000L, 10_000_000L, 300_000_000L},
            24_000_000_000L)),
    /**
     * iPad mini (6th generation), Wi-Fi: the phone's chip (A15) and the phone's build of the
     * system, as iPadOS. Its firmware is laid out as the phone's is, OS cryptex and all.
     */
    PAD("iPad14,1", "iPad mini (6th generation)", "iPad", "iPadOS", 1488f / 2266f, 1488,
            new Firmware("iPad14,1", "27.2.1", "24B156", "pad",
            "https://updates.cdn-apple.com/2026FallFCS/3817acb0-03ca-45b0-9e74-e37622c5d7a6/"
                    + "iPad_Fall_2021_27.2.1_24B156_Restore.ipsw",
            11076975641L,
            new String[] {
                    "Firmware/all_flash/DeviceTree.j310ap.im4p",
                    "141-08824-252.dmg",
                    "141-09336-234.dmg.aea",
                    "141-10472-224.dmg.aea"
            },
            // The ZIP stores 40094 bytes for the tree. fwprep checks its 40079 bytes after inflation.
            // The App cryptex is the phone's image, stored in 8965061 bytes here too.
            new long[] {40094L, 8965061L, 2415919104L, 8053063680L},
            new long[] {14_487_942_246L, 6_388_701_698L, 10_000_000L, 10_000_000L, 300_000_000L},
            50_000_000_000L)),
    /** MacBook Air (M1, J313AP). Universal macOS 27.2.1 (26B131) IPSW with OS and App cryptexes. */
    MAC("MacBookAir10,1", "MacBook Air", "Mac", "macOS", 16f / 9f, 1920,
            new Firmware("MacBookAir10,1", "27.2.1", "26B131", "mac",
            "https://updates.cdn-apple.com/2026FallFCS/c202a724-db7e-4d56-917b-110aa0226507/"
                    + "UniversalMac_27.2.1_26B131_Restore.ipsw",
            25595954706L,
            new String[] {
                    "Firmware/all_flash/DeviceTree.j313ap.im4p",
                    "141-12233-179.dmg",
                    "141-12293-176.dmg.aea",
                    "141-12228-174.dmg.aea"
            },
            // The tree inflates to 43208 bytes and the App cryptex (141-12233-179.dmg) to 54525952 bytes.
            new long[] {43125L, 32865328L, 2415919104L, 11274289152L},
            new long[] {18_000_000_000L, 6_440_000_000L, 10_000_000L, 10_000_000L, 300_000_000L},
            65_000_000_000L)),
    /**
     * Apple HomeView, the square tabletop touchscreen. It runs tvOS with BreadBoard for its
     * home. Its IPSW is laid out as the watch's: the shared cache is on the System volume.
     */
    HOMEVIEW("HomeAccessory17,1", "Apple HomeView", "HomeView", "HomeView Software", 1f, 1088,
            new Firmware("HomeAccessory17,1", "27.3", "24V669", "homeview",
            "https://updates.cdn-apple.com/2026FallFCS/3f1c29a3-3ef4-4b35-b4fd-c3db59a4fe11/"
                    + "HomeAccessory17,1,HomeAccessory17,2_27.3_24V669_Restore.ipsw",
            8534079936L,
            new String[] {"Firmware/all_flash/DeviceTree.j490ap.im4p", "141-74088-081.dmg.aea"},
            new long[] {48783L, 7449083904L},
            new long[] {13_322_605_482L, 0L, 10_000_000L, 10_000_000L, 300_000_000L},
            29_000_000_000L)),
    /**
     * Apple TV 4K (3rd generation), Wi-Fi. Apple publishes no IPSW of it, only the full OTA
     * update, which is downloaded whole (ota): fwprep takes the device tree out of it too.
     */
    TV("AppleTV14,1", "Apple TV 4K", "Apple TV", "tvOS", 16f / 9f, 3840,
            new Firmware("AppleTV14,1", "27.3", "24K312", "tv",
            "https://updates.cdn-apple.com/2026FallFCS/a93d10cd-4d00-446a-9de2-b795e2d4c68e/"
                    + "com_apple_MobileAsset_SoftwareUpdate/"
                    + "e5684ea174d0f327dbd3b8ecb297520eb0aa24f6d6d0a79facce1273800e80b3.aea",
            4966055936L,
            new String[] {"e5684ea174d0f327dbd3b8ecb297520eb0aa24f6d6d0a79facce1273800e80b3.aea"},
            new long[] {4966055936L},
            new long[] {11_990_000_000L, 0L, 10_000_000L, 10_000_000L, 300_000_000L},
            26_000_000_000L));

    /** The model, and what the guide calls the device and its system. */
    final String model, name, kind, system;
    /** The device's firmwares, the main one first. */
    final Firmware[] firmwares;
    /** The panel's shape until the first frame says. */
    final float aspect;
    /** The panel's width in its own pixels, likewise. */
    final int panelWidth;

    Device(String model, String name, String kind, String system, float aspect, int panelWidth, Firmware... firmwares) {
        this.model = model;
        this.name = name;
        this.kind = kind;
        this.system = system;
        this.aspect = aspect;
        this.panelWidth = panelWidth;
        this.firmwares = firmwares;
        for (Firmware f : firmwares) f.device = this;
    }

    /** This device's firmware that is chosen (files/device), or its main one while another device is. */
    Firmware firmware(Context c) {
        Firmware f = chosen;
        if (f == null) f = chosen = read(c);
        return f.device == this ? f : firmwares[0];
    }

    /**
     * Whether the device's system is iOS, a phone's or an iPad's: with SpringBoard, the apps
     * of the App Store's kind, and room for iDroid's own daemons, which are built for it.
     */
    boolean ios() {
        return this == PHONE || this == PAD;
    }

    /** Whether the device is an iPhone: the phone's own controls (quick actions, picture in picture). */
    boolean iphone() {
        return this == PHONE;
    }

    /** Whether the device runs tvOS, as an Apple TV and a HomeView do. */
    boolean tvos() {
        return this == TV || this == HOMEVIEW;
    }

    /** Whether the device accepts IPA app installs through idroid-installd. */
    boolean supportsIpa() {
        return ios() || this == TV;
    }

    /** Whether Android's Wi-Fi state feeds this guest's Wi-Fi UI (iOS wifid, macOS airportd). */
    boolean wifiBridge() {
        return ios() || this == MAC;
    }

    /** Whether the firmware is an OTA update, the one member being all of it, and not an IPSW. */
    boolean ota() {
        return this == TV;
    }

    /** Where this device's root, firmware and logs are. */
    File home(Context c) {
        return firmware(c).home(c);
    }

    /**
     * The devices in the order the guide and Settings list them: the phone, then the others
     * from the nearest to it to the furthest.
     */
    static Device[] listed() {
        return new Device[] {PHONE, PAD, MAC, WATCH, TV, HOMEVIEW, VISION};
    }

    /** Whether this device's firmware is installed (Firmware.installed). */
    boolean installed(Context c) {
        return firmware(c).installed(c);
    }

    /** The build the installed root says it is (Firmware.installedBuild). */
    String installedBuild(Context c) {
        return firmware(c).installedBuild(c);
    }

    /** Resolve the same physical panel for the settings preview and both guest renderers. */
    static PhoneDisplay phoneDisplay(Context c, int points, int quality) {
        android.hardware.display.DisplayManager dm = c.getSystemService(android.hardware.display.DisplayManager.class);
        android.view.Display d = dm.getDisplay(android.view.Display.DEFAULT_DISPLAY);
        android.view.Display.Mode mode = d == null ? null : d.getMode();
        int w = mode == null ? 0 : mode.getPhysicalWidth();
        int h = mode == null ? 0 : mode.getPhysicalHeight();
        android.os.PowerManager power = c.getSystemService(android.os.PowerManager.class);
        int longSide = Math.max(w, h);
        int navigation = mode == null ? 0 : navigationRoom(c, d, longSide);
        boolean immersive = c.getSharedPreferences(PhoneDisplay.PREFS, Context.MODE_PRIVATE)
                .getBoolean(PhoneDisplay.IMMERSIVE, false);
        return new PhoneDisplay(points, quality, power != null && power.isPowerSaveMode(),
                Math.min(w, h), longSide, navigation, immersive);
    }

    /** {@link PhoneDisplay#cameraHole} of this phone, for a picture that begins at the panel's top. */
    @SuppressWarnings("deprecation")
    static String cameraHole(Context c, PhoneDisplay display) {
        android.content.SharedPreferences panel = c.getSharedPreferences("panel", Context.MODE_PRIVATE);
        if (android.os.Build.VERSION.SDK_INT < 29 || panel.getBoolean(MainActivity.STATUS_ROOM, false)) return null;
        android.view.Display d = c.getSystemService(android.hardware.display.DisplayManager.class)
                .getDisplay(android.view.Display.DEFAULT_DISPLAY);
        android.view.DisplayCutout cutout = d == null ? null : d.getCutout();
        if (cutout == null) return null;
        java.util.List<android.graphics.Rect> rects = cutout.getBoundingRects();
        if (rects.size() != 1) return null;
        android.graphics.Point real = new android.graphics.Point();
        d.getRealSize(real);
        if (real.x <= 0 || real.y <= 0) return null;
        android.graphics.RectF hole = new android.graphics.RectF();
        // The rectangles go up to the edge; only the path has the hole's own outline.
        // Rasterize through Region so standalone leading move-to anchors (e.g. "M 0,0 M ..."
        // in OEM cutoutSpec strings) do not pull hole.top down to 0 in Path.computeBounds().
        android.graphics.Path outline = android.os.Build.VERSION.SDK_INT >= 31 ? cutout.getCutoutPath() : null;
        if (outline != null) {
            android.graphics.Region region = new android.graphics.Region();
            if (region.setPath(outline, new android.graphics.Region(0, 0, real.x, real.y))) {
                hole.set(region.getBounds());
            } else {
                hole.set(rects.get(0));
            }
        } else {
            hole.set(rects.get(0));
        }
        // Without a --phone-display option iOS has the iPhone 14's screen.
        int width = display == null ? 1170 : display.width, height = display == null ? 2532 : display.height;
        // Pixel-perfect, a smaller picture has a margin all around it.
        if (width < Math.min(real.x, real.y) && c.getSharedPreferences(PhoneDisplay.PREFS, Context.MODE_PRIVATE)
                .getBoolean(PhoneDisplay.PIXEL_PERFECT, false)) return null;
        return PhoneDisplay.cameraHole(width, height, display == null ? 3 : display.scale,
                navigationRoom(c, d, Math.max(real.x, real.y)), d.getRotation(), real.x, real.y,
                hole.left, hole.top, hole.right, hole.bottom);
    }

    /** What a navigation bar that stays shown takes of `longSide` pixels, or 0. */
    private static int navigationRoom(Context c, android.view.Display display, int longSide) {
        return android.os.Build.VERSION.SDK_INT >= 30
                && c.getSharedPreferences("panel", Context.MODE_PRIVATE).getBoolean(MainActivity.NAV_BAR, false)
                ? navigationHeight(c, display, longSide) : 0;
    }

    /** The persistent navigation bar in physical pixels, independent of transient visibility. */
    @android.annotation.TargetApi(30)
    private static int navigationHeight(Context c, android.view.Display display, int longSide) {
        try {
            // Kernel boots with an application context. Window metrics need a visual
            // context for the phone display even if Settings is on another display.
            Context window = c instanceof android.app.Activity && c.getDisplay() != null
                    && c.getDisplay().getDisplayId() == display.getDisplayId() ? c
                    : c.createDisplayContext(display).createWindowContext(
                            android.view.WindowManager.LayoutParams.TYPE_APPLICATION, null);
            android.view.WindowMetrics metrics = window.getSystemService(android.view.WindowManager.class)
                    .getMaximumWindowMetrics();
            android.graphics.Rect bounds = metrics.getBounds();
            android.graphics.Insets nav = metrics.getWindowInsets().getInsetsIgnoringVisibility(
                    android.view.WindowInsets.Type.navigationBars());
            int extent = Math.max(bounds.width(), bounds.height());
            int bar = Math.max(nav.bottom, Math.max(nav.left, nav.right));
            return extent > 0 ? Math.round((float) bar * longSide / extent) : 0;
        } catch (IllegalArgumentException | IllegalStateException unavailable) {
            return 0;
        }
    }

    /** Display metrics {widthPixels, heightPixels, densityDpi} for a specific display (or resources fallback). */
    @SuppressWarnings("deprecation")
    private static int[] displayMetrics(Context c, android.view.Display disp) {
        android.util.DisplayMetrics dm = new android.util.DisplayMetrics();
        int rawW, rawH;
        if (disp != null) {
            disp.getRealMetrics(dm);
            android.view.Display.Mode mode = disp.getMode();
            if (mode != null && mode.getPhysicalWidth() > 0 && mode.getPhysicalHeight() > 0) {
                rawW = mode.getPhysicalWidth();
                rawH = mode.getPhysicalHeight();
            } else {
                rawW = dm.widthPixels;
                rawH = dm.heightPixels;
            }
        } else {
            dm = c.getResources().getDisplayMetrics();
            rawW = dm.widthPixels;
            rawH = dm.heightPixels;
        }
        return new int[] {rawW, rawH, dm.densityDpi};
    }

    /** Target display metrics {widthPixels, heightPixels, densityDpi} for macOS. */
    static int[] macTargetDisplayMetrics(Context c) {
        android.hardware.display.DisplayManager dman = c.getSystemService(android.hardware.display.DisplayManager.class);
        android.view.Display disp = ExternalDisplay.pickBootDisplay(c);
        if (disp == null && dman != null) disp = dman.getDisplay(android.view.Display.DEFAULT_DISPLAY);
        return displayMetrics(c, disp);
    }

    /** Built-in display metrics {widthPixels, heightPixels, densityDpi} for local macOS Settings. */
    static int[] macLocalDisplayMetrics(Context c) {
        android.hardware.display.DisplayManager dman = c.getSystemService(android.hardware.display.DisplayManager.class);
        android.view.Display disp = dman != null ? dman.getDisplay(android.view.Display.DEFAULT_DISPLAY) : null;
        return displayMetrics(c, disp);
    }

    /** Optional max width cap for the local macOS display (0 = Auto / up to 2560 px). */
    enum MacResolutionCap {
        AUTO(0),
        W1920(1920),
        W1600(1600),
        W1440(1440),
        W1280(1280);

        private static final String PREF = "mac_local_max_width";
        final int maxWidth;

        MacResolutionCap(int maxWidth) {
            this.maxWidth = maxWidth;
        }

        static MacResolutionCap fromMaxWidth(int maxWidth) {
            for (MacResolutionCap cap : values()) if (cap.maxWidth == maxWidth) return cap;
            return AUTO;
        }

        static MacResolutionCap current(Context c) {
            String saved = c.getSharedPreferences("panel", Context.MODE_PRIVATE).getString(PREF, AUTO.name());
            try { return valueOf(saved); }
            catch (IllegalArgumentException e) { return AUTO; }
        }

        void save(Context c) {
            c.getSharedPreferences("panel", Context.MODE_PRIVATE).edit().putString(PREF, name()).apply();
        }
    }

    /** Preferred orientation for the local macOS display. */
    enum MacOrientation {
        LANDSCAPE(R.string.settings_mac_orientation_landscape),
        PORTRAIT(R.string.settings_mac_orientation_portrait);

        private static final String PREF = "mac_local_orientation";
        final int label;

        MacOrientation(int label) {
            this.label = label;
        }

        static MacOrientation current(Context c) {
            String saved = c.getSharedPreferences("panel", Context.MODE_PRIVATE).getString(PREF, LANDSCAPE.name());
            try { return valueOf(saved); }
            catch (IllegalArgumentException e) { return LANDSCAPE; }
        }

        void save(Context c) {
            c.getSharedPreferences("panel", Context.MODE_PRIVATE).edit().putString(PREF, name()).apply();
        }
    }

    /** Display geometry (w, h, ppi) for macOS matching this Android screen's aspect ratio. */
    static int[] macPanelGeometry(Context c) {
        android.view.Display external = ExternalDisplay.pickBootDisplay(c);
        int[] dm = external != null ? displayMetrics(c, external) : macLocalDisplayMetrics(c);
        boolean portrait = external == null && MacOrientation.current(c) == MacOrientation.PORTRAIT;
        return MacDesktop.resolvePanelGeometry(
                MacDesktopPrefs.load(c), external != null, MacResolutionCap.current(c).maxWidth,
                dm[0], dm[1], dm[2], portrait);
    }

    /**
     * The guide's words are about iOS on an iPhone; for another device they name its system
     * and it instead (styles kept), and an OTA update where that is what its firmware is.
     */
    CharSequence words(CharSequence text) {
        if (this == PHONE || text == null) return text;
        android.text.SpannableStringBuilder b = new android.text.SpannableStringBuilder(text);
        String[][] swaps = {{PHONE.name, name}, {PHONE.kind, kind}, {PHONE.system, system}, {"IPSW", ota() ? "OTA" : "IPSW"}};
        for (String[] swap : swaps)
            for (int at = 0; (at = b.toString().indexOf(swap[0], at)) >= 0; at += swap[1].length())
                b.replace(at, at + swap[0].length(), swap[1]);
        return b;
    }

    /** The firmware the app runs, once read from files/device. */
    private static volatile Firmware chosen;

    private static File choice(Context c) {
        return new File(c.getFilesDir(), "device");
    }

    /** The device the app is now. */
    static Device current(Context c) {
        if (WatchActivity.companion) return WATCH;
        Firmware f = chosen;
        if (f == null) f = chosen = read(c);
        return f.device;
    }

    static Device selected(Context c) {
        return read(c).device;
    }

    private static Firmware read(Context c) {
        try {
            Firmware f = Firmware.named(new String(Files.readAllBytes(choice(c).toPath()), StandardCharsets.UTF_8).trim());
            if (f != null) return f;
        } catch (IOException e) {
            // no choice made: the phone
        }
        return PHONE.firmwares[0];
    }

    /** Makes the app this firmware's device from now on; through Kernel.switchTo, which ends the one that runs. */
    static void select(Context c, Firmware f) {
        try {
            if (f == PHONE.firmwares[0]) Files.deleteIfExists(choice(c).toPath());
            else Files.write(choice(c).toPath(), f.key.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            android.util.Log.w("iDroid", "cannot keep the choice of device", e);
            return;
        }
        chosen = f;
    }
}
