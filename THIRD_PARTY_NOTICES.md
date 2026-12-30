# THIRD-PARTY NOTICES

DARKO MINER invokes the XMRig executable as a separate child process.

## XMRig
- Project: https://github.com/xmrig/xmrig
- License: GNU General Public License v3.0 (GPL-3.0)
- Source version selected by the Android build helper: v6.26.0
- The corresponding source is downloaded from the upstream project during the build.

## Android build helper
- Project: https://github.com/XMRig-for-Android/xmrig-for-android
- Pinned source commit: 9e227e960863057b230b9d6c5c517e4d4b934fba
- License: MIT
- Its build script is used to prepare Android-compatible native dependencies and build XMRig.
- The project's optional xmrig.patch is intentionally not applied because it changes XMRig's donation-strategy destination.

## Native dependencies
The Android helper builds libuv, hwloc and OpenSSL for the Android target. Their individual license and source notices are available from their respective upstream projects:
- libuv: https://github.com/libuv/libuv
- hwloc: https://github.com/open-mpi/hwloc
- OpenSSL: https://github.com/openssl/openssl

This notice is informational and does not replace the license texts that accompany the upstream source distributions. When distributing binaries, comply with the applicable GPLv3 and third-party license obligations and make corresponding source and notices available as required.
