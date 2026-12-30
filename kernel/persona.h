// SPDX-License-Identifier: GPL-3.0-or-later

// Which persona a voucher has for the process that receives it. XNU redeems a voucher's bank
// attribute for the receiving task (osfmk/bank/bank.c, MACH_VOUCHER_ATTR_AUTO_REDEEM): only a
// process in a system or system proxy persona may take on another persona, and if its own is
// one user's, only another of the same user's. For any other receiver the voucher comes to
// stand for its own persona: an app extension that fileproviderd calls from the system proxy
// persona goes on as its user.
#pragma once
#include <cstdint>
#include <cstdio>
#include <cstring>

#include "proc.h"

namespace idroid {

// The system proxy persona this kernel makes itself, with uid 0. launchd makes its own and puts
// no process of a booted iPhone in this one; were it no user's, as launchd's is, launchd would
// take it and run daemons in it. So the uid stays, and the rule below reads it as no user's.
constexpr uint32_t kPresetProxyPersona = 1001;

// `info` is the persona table: `n` entries of struct kpersona_info. `own` is the receiver's
// persona, `sent` the voucher's.
inline uint32_t persona_for_receiver(const uint8_t (*info)[348], int n, uint32_t own, uint32_t sent) {
  // In no persona: on a Mac, XNU lets the system's programs take on any. launchd is in none
  // here too, and goes on getting what was sent. The system persona is no one user's.
  if (own == sent || own == proc::kNoPersona || own == proc::kSystemPersona) return sent;
  constexpr uint32_t kNoUser = 0xffffffffu;
  bool own_found = false, sent_found = false, may_adopt = false;
  uint32_t own_uid = kNoUser, sent_uid = kNoUser;
  for (int i = 0; i < n; ++i) {
    uint32_t version, id, uid;
    int32_t type;
    memcpy(&version, info[i], 4);
    memcpy(&id, info[i] + 4, 4);
    memcpy(&type, info[i] + 8, 4);
    memcpy(&uid, info[i] + 344, 4);
    // PERSONA_INFO_V1 ends before the uid; XNU keeps KAUTH_UID_NONE (-101) then.
    if (version < 2 || uid == 0xffffff9bu || (id == kPresetProxyPersona && uid == 0)) uid = kNoUser;
    // Two records can have one id here (XNU refuses the second). The first counts, as for persona(2).
    if (id == own && !own_found) {
      own_found = true;
      may_adopt = type == 4 /*PERSONA_SYSTEM*/ || type == 6 /*PERSONA_SYSTEM_PROXY*/;
      own_uid = uid;
    } else if (id == sent && !sent_found) {
      sent_found = true;
      sent_uid = uid;
    }
  }
  return may_adopt && (own_uid == kNoUser || own_uid == sent_uid) ? sent : own;
}

inline void persona_fill(uint8_t* info, uint32_t id, int32_t type, uint32_t uid, const char* name) {
  memset(info, 0, 348);
  uint32_t v = 2;  // PERSONA_INFO_V2
  memcpy(info, &v, 4);
  memcpy(info + 4, &id, 4);
  memcpy(info + 8, &type, 4);
  memcpy(info + 12, &uid, 4);   // gid
  memcpy(info + 84, &uid, 4);   // gmuid
  snprintf(reinterpret_cast<char*>(info + 88), 256, "%s", name);
  memcpy(info + 344, &uid, 4);  // uid
}

// What a set-up device has before anything asks: the mobile user's personal persona and the
// system proxy persona launchd looks up. Returns how many.
inline int preset_personas(uint8_t (*info)[348], bool ios18, bool tv, bool watch) {
  // tvOS usermanagerd registers all personas itself, including the system one.
  if (tv) return 0;
  int n = 0;
  // usermanagerd derives uid 501's personal persona unique string as this UUID and skips
  // kpersona_palloc when id 1000 already exists; containermanagerd validates queries by it.
  // iOS 18's makes up a random one, keeps it in /var/keybags/persona.kb and registers 1000
  // under it if the id is free. With this one there instead, containermanagerd knows no app's
  // user and gives out no app group container.
  if (!ios18)
    persona_fill(info[n++], 1000, 5 /*PERSONA_DEFAULT*/, 501, "FEEDEEEE-DDDD-CCCC-BBBB-0000000001F5");
  persona_fill(info[n++], kPresetProxyPersona, 6 /*PERSONA_SYSTEM_PROXY*/, 0, "systemproxy");
  // A watch's launchd spawns nothing into a persona, and its daemons still ask for the
  // caller's (containermanagerd refuses a client without one): there every process is
  // in the kernel's system persona unless it was put in another.
  if (watch) persona_fill(info[n++], proc::kSystemPersona, 4 /*PERSONA_SYSTEM*/, 0, "system");
  return n;
}

}  // namespace idroid
