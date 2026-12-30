// SPDX-License-Identifier: GPL-3.0-or-later

// Callers that use x18 as a scratch register across calls into libSystem and the Objective-C
// runtime: these read this thread's data (TPIDRRO_EL0, which the prepared cache has in x18)
// even so, and leave the caller's x18 alone.
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>

// Enter the allocator with a scratch value in x18. Check it survived the
// call, then restore the platform register before returning to C.
extern int scratch_memalign(void**, size_t, size_t, uintptr_t);
asm(".text\n"
    ".p2align 2\n"
    "_scratch_memalign:\n"
    "  stp x18, x30, [sp, #-32]!\n"
    "  str x3, [sp, #16]\n"
    "  mov x18, x3\n"
    "  bl _posix_memalign\n"
    "  ldr x9, [sp, #16]\n"
    "  cmp x9, x18\n"
    "  csinv w0, w0, wzr, eq\n"
    "  ldp x18, x30, [sp], #32\n"
    "  ret\n");

// The Objective-C runtime also reads thread data outside libSystem.
extern void* scratch_pool_push(uintptr_t);
extern void objc_autoreleasePoolPop(void*);
asm(".text\n"
    ".p2align 2\n"
    "_scratch_pool_push:\n"
    "  stp x18, x30, [sp, #-32]!\n"
    "  str x0, [sp, #16]\n"
    "  mov x18, x0\n"
    "  bl _objc_autoreleasePoolPush\n"
    "  ldr x9, [sp, #16]\n"
    "  cmp x9, x18\n"
    "  csel x0, x0, xzr, eq\n"
    "  ldp x18, x30, [sp], #32\n"
    "  ret\n");

int main(void) {
  int bad = 0;
  // libsystem_malloc must read this thread's TSD even when x18 is nonzero.
  {
    void* p = NULL;
    int r = scratch_memalign(&p, 16, 32, 0x494);
    int ok = r == 0 && p && !((uintptr_t)p & 15);
    free(p);
    printf("posix_memalign with scratch x18: %s\n", ok ? "ok" : "FAIL");
    bad += !ok;
  }

  {
    void* outer = scratch_pool_push(0x1a7c);
    void* inner = outer ? scratch_pool_push(0x1a7c) : NULL;
    int ok = outer && inner && outer != inner;
    if (inner) objc_autoreleasePoolPop(inner);
    if (outer) objc_autoreleasePoolPop(outer);
    printf("nested autorelease pools with scratch x18: %s\n", ok ? "ok" : "FAIL");
    bad += !ok;
  }

  printf(bad ? "FAILED\n" : "done\n");
  return bad ? 1 : 0;
}
