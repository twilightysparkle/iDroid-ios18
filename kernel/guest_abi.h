// SPDX-License-Identifier: GPL-3.0-or-later

// The parts of the kernel's interface that differ between the iOS releases a root can hold:
// layouts that the guest's own libraries read and write, so ikernel has to use the ones of the
// release in the root. identity::abi() chooses, once, at start; every module's default is
// iOS 27's, which is also what every other system (watchOS, tvOS, visionOS, macOS) gets.
//
// Origin: the offsets the accessors in each release's libsystem_kernel, IOKit and
// IOSurface.framework use (iOS 18.6.2 22G100 and iOS 27.2.1 24B156, iPhone14,7).
#pragma once
#include <cstdint>

namespace idroid {

// The deferred reclamation ring that libmalloc shares with the kernel (vm.cpp): where its
// indices and its first entry are. An entry is the same 16 bytes in both.
struct ReclaimAbi {
  uint32_t head, tail, busy, entries;
  // Whether allocate's reply has a time after the address, and flush's and resize's have the
  // bytes reclaimed and a time. Without them, the accounting update is a MIG call (4824).
  bool extended_replies;
};

// A surface's bulk attachments (iosurface.cpp). The fields are at the same offsets in both;
// iOS 27 has four more of them at the end.
struct SurfaceAbi {
  uint32_t request;            // method 27's argument: its size, and in it
  uint32_t have, changed, id;  //   the bytes given, the mask of changed fields, the surface
  uint32_t bulk_size;          // the attachments' bytes
  uint32_t state_bulk;         // where they are in the surface's state page
  uint64_t mask;               // the bits of `changed` that stand for a field
};

struct GuestAbi {
  ReclaimAbi reclaim;
  SurfaceAbi surface;
  // Whether digitizer and pointer events in a HID queue have doubles, not 16.16 fixed point.
  bool hid_doubles;
  // A TCP flow's descriptor in a network statistics message (bsd_net.cpp): what follows it is
  // read as extension items.
  uint32_t nstat_tcp_size;
  // CoreMotion's reports in a HID event, device motion (version 3) and compass (version 2): it
  // refuses one of another length. iOS 27 has eight bytes more at the end of both.
  uint32_t motion_report, compass_report;
  // Wi-Fi's RSSI_CHANGED (wifi.cpp): its length, and where the transmit speed is in it.
  uint32_t wifi_signal_size, wifi_signal_tx_rate;
};

inline constexpr GuestAbi kAbi27 = {
    {0x58, 0x68, 0x60, 0x80, true},
    {0xa0, 0x88, 0x90, 0x98, 0x84, 0x34, 0x3fffff},
    true,
    376,
    60, 108,
    0x250, 0x90,
};

inline constexpr GuestAbi kAbi18 = {
    {0x18, 0x20, 0x28, 0x30, false},
    {0x90, 0x78, 0x80, 0x88, 0x74, 0x30, 0x3ffff},
    false,
    344,
    52, 100,
    0x14c, 0x40,
};

}  // namespace idroid
