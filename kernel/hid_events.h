// SPDX-License-Identifier: GPL-3.0-or-later

// Digitizer and pointer events as a HID service's queue carries them: per event a header, then
// the event's data, as IOHIDEventCreateWithBytes reads them. ikernel makes them as iOS 27 has
// them, with doubles. iOS 18 has the same fields in the same order, packed, with 16.16 fixed
// point in the doubles' place, and one header for the whole entry, where iOS 27's has one before
// every event: hid_events_to_fixed() rewrites a queue entry for it.
//
// Origin of the iOS 18 layout: IOKit's own field accessors on 22G100, and its reader,
// __IOHIDEventCreateWithBytesHelper, for the header. The six values from quality to accuracy
// were not seen one by one: they fill the gap between two that were.
#pragma once
#include <cmath>
#include <cstdint>
#include <cstring>

namespace idroid::iokit {

struct HidEventHeader {
  uint64_t timestamp, sender;
  uint32_t options, attribute_length, event_count;
} __attribute__((packed));

struct HidDigitizerEventData {  // IOHIDDigitizerEventData, 160 bytes
  uint32_t size, type, options;
  uint8_t depth, reserved[3];
  double x, y, z;  // 0..1 across the surface
  uint32_t transducer_index, transducer_type, identity, event_mask, child_event_mask, button_mask;
  double tip_pressure, barrel_pressure, twist;
  uint32_t orientation_type, pad;
  double quality, density, irregularity, major_radius, minor_radius, accuracy;
  uint32_t generation, will_update_mask, did_update_mask, pad2;
};
static_assert(sizeof(HidDigitizerEventData) == 160);

struct HidPointerEventData {  // IOHIDPointerEventData, 48 bytes
  uint32_t size, type, options;
  uint8_t depth, reserved[3];
  double x, y, z;
  uint32_t button_mask, pad;
};
static_assert(sizeof(HidPointerEventData) == 48);

struct HidDigitizerEventDataFixed {  // iOS 18's, 104 bytes
  uint32_t size, type, options;
  uint8_t depth, reserved[3];
  int32_t x, y, z;
  uint32_t transducer_index, transducer_type, identity, event_mask, child_event_mask, button_mask;
  int32_t tip_pressure, barrel_pressure, twist;
  uint32_t orientation_type;
  int32_t quality, density, irregularity, major_radius, minor_radius, accuracy;
  uint32_t generation, will_update_mask, did_update_mask;
};
static_assert(sizeof(HidDigitizerEventDataFixed) == 104);

struct HidPointerEventDataFixed {  // iOS 18's, 32 bytes
  uint32_t size, type, options;
  uint8_t depth, reserved[3];
  int32_t x, y, z;
  uint32_t button_mask;
};
static_assert(sizeof(HidPointerEventDataFixed) == 32);

inline constexpr uint32_t kHidTypeDigitizer = 11, kHidTypePointer = 17;  // kIOHIDEventType*

// Signed 16.16 fixed point: the nearest value, or the end of the range it is past.
inline int32_t hid_fixed(double v) {
  if (std::isnan(v)) return 0;
  const double scaled = v * 65536.0;
  if (scaled >= 2147483647.0) return INT32_MAX;
  if (scaled <= -2147483648.0) return INT32_MIN;
  return static_cast<int32_t>(std::lround(scaled));
}

inline HidDigitizerEventDataFixed hid_to_fixed(const HidDigitizerEventData& e) {
  HidDigitizerEventDataFixed f{};
  f.size = sizeof f, f.type = e.type, f.options = e.options, f.depth = e.depth;
  f.x = hid_fixed(e.x), f.y = hid_fixed(e.y), f.z = hid_fixed(e.z);
  f.transducer_index = e.transducer_index, f.transducer_type = e.transducer_type;
  f.identity = e.identity, f.event_mask = e.event_mask;
  f.child_event_mask = e.child_event_mask, f.button_mask = e.button_mask;
  f.tip_pressure = hid_fixed(e.tip_pressure), f.barrel_pressure = hid_fixed(e.barrel_pressure);
  f.twist = hid_fixed(e.twist), f.orientation_type = e.orientation_type;
  f.quality = hid_fixed(e.quality), f.density = hid_fixed(e.density);
  f.irregularity = hid_fixed(e.irregularity), f.major_radius = hid_fixed(e.major_radius);
  f.minor_radius = hid_fixed(e.minor_radius), f.accuracy = hid_fixed(e.accuracy);
  f.generation = e.generation, f.will_update_mask = e.will_update_mask;
  f.did_update_mask = e.did_update_mask;
  return f;
}

inline HidPointerEventDataFixed hid_to_fixed(const HidPointerEventData& e) {
  HidPointerEventDataFixed f{};
  f.size = sizeof f, f.type = e.type, f.options = e.options, f.depth = e.depth;
  f.x = hid_fixed(e.x), f.y = hid_fixed(e.y), f.z = hid_fixed(e.z);
  f.button_mask = e.button_mask;
  return f;
}

// Rewrites the `size` bytes of events at `entry` in place and returns their new size, which is
// never larger. An event of another type (a pointer's button children) stays as it is.
inline uint32_t hid_events_to_fixed(void* entry, uint32_t size) {
  auto* base = static_cast<uint8_t*>(entry);
  uint32_t from = 0, to = 0;
  while (size - from >= sizeof(HidEventHeader) + 2 * sizeof(uint32_t)) {
    uint32_t head[2];  // the event's size and type
    memcpy(head, base + from + sizeof(HidEventHeader), sizeof head);
    if (head[0] < sizeof head || head[0] > size - from - sizeof(HidEventHeader)) break;
    // The first event's header stands for all: its event_count is the entry's.
    if (!from) to = sizeof(HidEventHeader);
    from += sizeof(HidEventHeader);
    auto convert = [&](auto e) {
      memcpy(&e, base + from, sizeof e);
      const auto f = hid_to_fixed(e);
      memcpy(base + to, &f, sizeof f);
      to += sizeof f;
    };
    if (head[1] == kHidTypeDigitizer && head[0] == sizeof(HidDigitizerEventData)) {
      convert(HidDigitizerEventData{});
    } else if (head[1] == kHidTypePointer && head[0] == sizeof(HidPointerEventData)) {
      convert(HidPointerEventData{});
    } else {
      memmove(base + to, base + from, head[0]);
      to += head[0];
    }
    from += head[0];
  }
  return to;
}

}  // namespace idroid::iokit
