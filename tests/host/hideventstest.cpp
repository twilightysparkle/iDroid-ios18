// SPDX-License-Identifier: GPL-3.0-or-later

// Host test of the iOS 18 form of digitizer and pointer events (kernel/hid_events.h): each
// field at its own offset, the fixed-point values, and the entry's other events untouched.
//   scripts/test-host.sh
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <limits>
#include <vector>

#include "../../kernel/hid_events.h"

using namespace idroid::iokit;

static int failures;

static void check(bool ok, const char* what) {
  printf("%s %s\n", ok ? "ok" : "FAIL", what);
  if (!ok) ++failures;
}

static uint32_t word(const std::vector<uint8_t>& b, size_t at) {
  uint32_t v = 0;
  if (at + 4 <= b.size()) memcpy(&v, b.data() + at, 4);
  return v;
}

template <class T>
static void append(std::vector<uint8_t>& b, const T& v) {
  const auto* p = reinterpret_cast<const uint8_t*>(&v);
  b.insert(b.end(), p, p + sizeof v);
}

static HidEventHeader header(uint32_t options, uint32_t count) {
  HidEventHeader h{};
  h.timestamp = 0x1122334455667788, h.sender = 0x99, h.options = options, h.event_count = count;
  return h;
}

int main() {
  const double inf = std::numeric_limits<double>::infinity();
  check(hid_fixed(0) == 0 && hid_fixed(1) == 0x10000 && hid_fixed(-1) == -0x10000, "whole numbers");
  check(hid_fixed(0.5 / 65536) == 1 && hid_fixed(0.49 / 65536) == 0 && hid_fixed(-0.5 / 65536) == -1,
        "the nearest value");
  check(hid_fixed(32768) == INT32_MAX && hid_fixed(1e300) == INT32_MAX && hid_fixed(inf) == INT32_MAX &&
            hid_fixed(-32768) == INT32_MIN && hid_fixed(-1e300) == INT32_MIN && hid_fixed(-inf) == INT32_MIN,
        "past the range: its end");
  check(hid_fixed(std::numeric_limits<double>::quiet_NaN()) == 0, "not a number: 0");

  // A digitizer event with every field different, after its header (28 bytes).
  {
    HidDigitizerEventData e{};
    e.size = sizeof e, e.type = 11, e.options = 0x30001, e.depth = 1;
    e.x = 1, e.y = -2, e.z = 3;
    e.transducer_index = 104, e.transducer_type = 105, e.identity = 106;
    e.event_mask = 107, e.child_event_mask = 108, e.button_mask = 109;
    e.tip_pressure = 10, e.barrel_pressure = 11, e.twist = 12;
    e.orientation_type = 113, e.pad = 0xdead;
    e.quality = 14, e.density = 15, e.irregularity = 16;
    e.major_radius = 17, e.minor_radius = 18, e.accuracy = 19;
    e.generation = 120, e.will_update_mask = 121, e.did_update_mask = 122, e.pad2 = 0xdead;
    std::vector<uint8_t> b;
    append(b, header(0x30001, 1));
    append(b, e);
    const std::vector<uint8_t> head(b.begin(), b.begin() + 28);
    b.resize(hid_events_to_fixed(b.data(), static_cast<uint32_t>(b.size())));
    check(b.size() == 28 + 104 && !memcmp(b.data(), head.data(), 28), "digitizer: 104 bytes after the same header");
    const uint32_t want[26] = {104, 11, 0x30001, 1, 1u << 16, static_cast<uint32_t>(-2 * 65536), 3u << 16,
                               104, 105, 106, 107, 108, 109, 10u << 16, 11u << 16, 12u << 16, 113,
                               14u << 16, 15u << 16, 16u << 16, 17u << 16, 18u << 16, 19u << 16, 120, 121, 122};
    bool same = true;
    for (size_t i = 0; i < 26; ++i)
      if (word(b, 28 + 4 * i) != want[i]) {
        printf("  at %#zx: %#x, want %#x\n", 4 * i, word(b, 28 + 4 * i), want[i]);
        same = false;
      }
    check(same, "digitizer: each field at its place");
  }

  // A hand and two fingers, as touch_from_host queues them: one header, then the three events.
  {
    std::vector<uint8_t> b;
    for (uint32_t k = 0; k < 3; ++k) {
      HidDigitizerEventData e{};
      e.size = sizeof e, e.type = 11, e.x = 0.25 * k, e.identity = k;
      append(b, header(k, 3));
      append(b, e);
    }
    b.resize(hid_events_to_fixed(b.data(), static_cast<uint32_t>(b.size())));
    bool same = b.size() == 28 + 3 * 104 && word(b, 16) == 0 && word(b, 24) == 3;
    for (uint32_t k = 0; k < 3; ++k)
      same = same && word(b, 104 * k + 28) == 104 && word(b, 104 * k + 28 + 0x10) == k << 14 &&
             word(b, 104 * k + 28 + 0x24) == k;
    check(same, "several events in an entry");
  }

  // A pointer event with a button child, which is the same in both releases.
  {
    HidPointerEventData e{};
    e.size = sizeof e, e.type = 17, e.x = -1.5, e.y = 2.25, e.z = 40000, e.button_mask = 5, e.pad = 0xdead;
    std::vector<uint8_t> b, button;
    append(b, header(0, 2));
    append(b, e);
    append(button, header(1, 1));
    for (uint32_t v : {32u, 2u, 1u, 1u, 5u, 0x10000u, 0x101u, 1u}) append(button, v);
    b.insert(b.end(), button.begin(), button.end());
    b.resize(hid_events_to_fixed(b.data(), static_cast<uint32_t>(b.size())));
    check(b.size() == 28 + 32 + 32 && word(b, 28) == 32 && word(b, 32) == 17 &&
              word(b, 28 + 0x10) == static_cast<uint32_t>(-0x18000) && word(b, 28 + 0x14) == 0x24000 &&
              word(b, 28 + 0x18) == static_cast<uint32_t>(INT32_MAX) && word(b, 28 + 0x1c) == 5,
          "pointer: each field at its place");
    check(b.size() == 92 && !memcmp(b.data() + 60, button.data() + 28, 32),
          "its button child follows, unchanged and without its header");
  }

  // An orientation with its time in a vendor-defined child: neither has a double, and still
  // only the entry's own header stays.
  {
    std::vector<uint8_t> b;
    append(b, header(0, 2));
    for (uint32_t v : {36u, 10u, 0u, 0u, 103u, 0u, 0u, 0u, 1u}) append(b, v);
    append(b, header(0, 1));
    for (uint32_t v : {36u, 1u, 0u, 1u, 0x2ff15u, 0u, 8u, 0x23456789u, 1u}) append(b, v);
    std::vector<uint8_t> want(b.begin(), b.begin() + 28 + 36);
    want.insert(want.end(), b.begin() + 28 + 36 + 28, b.end());
    b.resize(hid_events_to_fixed(b.data(), static_cast<uint32_t>(b.size())));
    check(b == want, "events without doubles: the child follows its parent, without its header");
  }

  printf(failures ? "FAIL\n" : "done\n");
  return failures ? 1 : 0;
}
