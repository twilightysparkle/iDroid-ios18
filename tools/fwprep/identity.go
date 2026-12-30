// SPDX-License-Identifier: GPL-3.0-or-later

package main

import (
	"fmt"
	"os"
	"path/filepath"
	"strings"

	"github.com/blacktop/go-plist"
)

// The device ikernel answers as (kernel/identity.h), where the root's firmware is not the
// phone's: the device tree's model, board and target type, the system version of the root,
// and the panel. The root of an iPhone14,7 on iOS 27 has no such file, and ikernel answers as it
// always has; one on another release has it, or it would be taken for iOS 27's.
const identityFile = "identity"

const phoneModel = "iPhone14,7"

// The built-in panels, in pixels and pixels an inch, by model (Apple's published sizes).
var panels = map[string][3]int{
	// Monocular guest display, not the resolution of either physical panel.
	visionDevice:        {1920, 1080, 264},
	"HomeAccessory17,1": {1088, 1088, 220},
	"AppleTV14,1":       {3840, 2160, 160},
	"Watch7,1":          {352, 430, 326}, "Watch7,3": {352, 430, 326}, // Series 9, 41 mm
	"Watch7,2": {396, 484, 326}, "Watch7,4": {396, 484, 326}, // Series 9, 45 mm
	"Watch7,5":       {410, 502, 338},   // Ultra 2
	"MacBookAir10,1": {2560, 1600, 227}, // MacBook Air 13" M1
	// iPad mini (6th generation)
	"iPad14,1": {1488, 2266, 326}, "iPad14,2": {1488, 2266, 326},
}

// The kernel of a release that is not the one ikernel names by default, by the root's build:
// kern.osrelease and kern.version, as its kernelcache has them.
var kernels = map[string][2]string{
	"22G100": {"24.6.0", "Darwin Kernel Version 24.6.0: Tue Jul 15 21:54:59 PDT 2025; root:xnu-11417.140.69~16/RELEASE_ARM64_T8110"}, // iOS 18.6.2
}

type systemVersion struct {
	ProductVersion      string
	ProductBuildVersion string
}

// readSystemVersion is the root's SystemVersion.plist, or nothing where it cannot be read.
func readSystemVersion(root string) (sv systemVersion) {
	b, err := os.ReadFile(filepath.Join(root, "System/Library/CoreServices/SystemVersion.plist"))
	if err != nil {
		return systemVersion{}
	}
	if _, err := plist.Unmarshal(b, &sv); err != nil {
		return systemVersion{}
	}
	return sv
}

// writeIdentity writes or removes the identity beside the registry in dir, which is
// System/Library/Caches/idroid of a root (or of a directory with nothing else in it).
func writeIdentity(dir string, dt *dtNode) error {
	path := filepath.Join(dir, identityFile)
	m, _ := dt.prop("model")
	model := cstr(m)
	sv := readSystemVersion(filepath.Join(dir, "../../../.."))
	major, _, _ := strings.Cut(sv.ProductVersion, ".")
	if model == "" || model == phoneModel && (major == "" || major == "27") {
		if err := os.Remove(path); err != nil && !os.IsNotExist(err) {
			return err
		}
		return nil
	}
	c, _ := dt.prop("compatible")
	t, _ := dt.prop("target-type")
	lines := []string{"machine=" + model, "board=" + cstr(c), "target_type=" + cstr(t)}
	if strings.HasPrefix(model, "Watch") {
		lines = append(lines, "hostname=Apple-Watch")
	} else if model == visionDevice {
		lines = append(lines, "hostname=Apple-Vision-Pro")
	} else if model == "HomeAccessory17,1" {
		lines = append(lines, "hostname=HomeView")
	} else if strings.HasPrefix(model, "AppleTV") {
		lines = append(lines, "hostname=Apple-TV")
	} else if strings.HasPrefix(model, "Mac") {
		lines = append(lines, "hostname=Mac")
	}
	if strings.HasPrefix(model, "iPad") {
		lines = append(lines, "hostname=iPad")
	}
	if sv != (systemVersion{}) {
		lines = append(lines, "os_version="+sv.ProductVersion, "os_build="+sv.ProductBuildVersion)
	}
	if k, ok := kernels[sv.ProductBuildVersion]; ok && model == phoneModel {
		lines = append(lines, "os_release="+k[0], "kern_version="+k[1])
	}
	if p, ok := panels[model]; ok {
		lines = append(lines, fmt.Sprintf("panel_width=%d", p[0]), fmt.Sprintf("panel_height=%d", p[1]),
			fmt.Sprintf("panel_ppi=%d", p[2]))
	}
	return writeFileAtomic(path, []byte(strings.Join(lines, "\n")+"\n"))
}
