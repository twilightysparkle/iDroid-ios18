// SPDX-License-Identifier: GPL-3.0-or-later

// The release of the root a test runs on, for what iOS 18 and iOS 27 do differently.
#pragma once
#include <stdlib.h>
#include <sys/sysctl.h>

// Before the generation of iOS 27 (iOS 18.6.2 is the one there is). An unknown release is not.
static inline int before_ios27(void) {
  char version[32] = "";
  size_t size = sizeof version - 1;
  if (sysctlbyname("kern.osproductversion", version, &size, NULL, 0) != 0) return 0;
  const int major = atoi(version);
  return major > 0 && major < 27;
}
