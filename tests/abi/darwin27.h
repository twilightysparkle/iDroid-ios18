// SPDX-License-Identifier: GPL-3.0-or-later

// pipe2(2) and dup3(2), new in Darwin 27: an older release's libsystem_kernel has neither, and
// a program that runs there finds NULL in their place. ikernel answers the two system calls
// whatever the root's release is, so there the tests make them themselves (148 and 149).
#pragma once
#include <errno.h>
#include <stdint.h>
#include <unistd.h>

#pragma clang diagnostic push
#pragma clang diagnostic ignored "-Wunguarded-availability"
#pragma clang diagnostic ignored "-Wunguarded-availability-new"
#pragma clang diagnostic ignored "-Wtautological-pointer-compare"
#pragma clang diagnostic ignored "-Wpointer-bool-conversion"

// Returns x0, or -1 with errno where the carry flag says the call failed; *second is x1.
static inline int darwin27_call(int number, uint64_t a, uint64_t b, uint64_t c, int* second) {
  register uint64_t x0 asm("x0") = a;
  register uint64_t x1 asm("x1") = b;
  register uint64_t x2 asm("x2") = c;
  register uint64_t x16 asm("x16") = (uint64_t)number;
  uint64_t failed;
  asm volatile("svc #0x80\n\tcset %2, cs"
               : "+r"(x0), "+r"(x1), "=&r"(failed) : "r"(x2), "r"(x16) : "x17", "cc", "memory");
  if (failed) {
    errno = (int)x0;
    return -1;
  }
  if (second) *second = (int)x1;
  return (int)x0;
}

static inline int darwin27_pipe2(int fds[2], int flags) {
  if (&pipe2 != NULL) return pipe2(fds, flags);
  int write_end = -1;
  const int read_end = darwin27_call(148, (uint64_t)(uintptr_t)fds, (uint64_t)flags, 0, &write_end);
  if (read_end < 0) return -1;
  fds[0] = read_end;
  fds[1] = write_end;
  return 0;
}

static inline int darwin27_dup3(int from, int to, int flags) {
  if (&dup3 != NULL) return dup3(from, to, flags);
  return darwin27_call(149, (uint64_t)from, (uint64_t)to, (uint64_t)flags, NULL);
}
#pragma clang diagnostic pop

#define pipe2(fds, flags) darwin27_pipe2(fds, flags)
#define dup3(from, to, flags) darwin27_dup3(from, to, flags)
