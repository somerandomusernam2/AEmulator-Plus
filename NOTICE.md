# AEmulator Plus modification notice

**AEmulator Plus** is a modified fork of
[drel4/AEmulator-Sunset](https://github.com/drel4/AEmulator-Sunset), which is a modified fork of [uxazu/AEmulator](https://github.com/uxazu/AEmulator). It remains licensed
under the GNU General Public License, version 3; see [LICENSE](LICENSE).

The upstream project grew from the HTC Desire HD and HTC One M7 emulators by
the [original engine author](https://t.me/istratiit_ech). Those credits and the
upstream Git history are intentionally preserved.

**Modification statement:** AEmulator Plus was derived from AEmulator Sunset
`0.0.0.3-sunset.30`. Modifications by somerandomusernam2 (GitHub display name
somerandomusername2) are dated from 2026-10-04; the individual changes are recorded in this
repository's Git history. Files modified for Plus carry a dated
"Modified for AEmulator Plus" notice.

This work has been
modified by somerandomusernam2 and contributors to AEmulator Sunset. Original copyright,
license notices, credits and Git history are retained; no upstream authorship
is claimed for Plus's additions.

Source code for AEmulator Plus releases, including the exact tagged revision
used to build each APK, is published at:

<https://github.com/somerandomusernam2/AEmulator-Plus>

The Plus and Sunset application and fork-owned modifications are released under GPL-3.0.
This does not relicense independently licensed dependencies or user firmware.
See [build/source instructions](docs/build-source.md) and the
[source/licensing audit](docs/license-audit.md).

## Dated modifications

- **2026-10-04**: fork of Sunset `0.0.0.3-sunset.30`; Plus application changes
  (settings, importers, UI, helper bridges) from this date onward.
- **2026-10-11**: host microphone input. Added the host-side bridge
  (`app/src/main/java/app/aemu/core/MicBridge.kt`, `MicProtocol.kt`), the
  guest-side channel in `native/audiohal/audio_hal.c` and rebuilt the six
  `app/src/main/assets/engines/kk/audio.primary.*.so` libraries from that
  source with `native/audiohal/build-zig.sh` (LLVM/`zig cc`, no NDK). These six
  binaries are now reproducible from source tracked in this repository;
  `audio.primary.default.so` (the inherited HTC-layout HAL for Sense ROMs) is
  unchanged and still has no source mapping here.
- **2026-10-12**: merged from the AEmulator Super Plus fork (itself forked from Plus `0.0.0.2.9`;
  GPL-3.0), by manual diff against the fork point. Only these
  features were taken: European Portuguese (`pt-PT`: `app/l10n/langs/pt-PT.py`,
  `app/src/main/res/values-pt-rPT/strings.xml`, language list and `locales_config.xml`); Wi-Fi signal
  strength and nearby (locked) networks (`WifiEmu.kt`, `app/guest-wifi/**` and the rebuilt
  `aemu-wifi.jar`); configurable fake SIM cards (`SimCard.kt`, `SimSettings.kt`, `LegacySimIo.kt`, the
  SIM handling in `RilStub` in `Stubs.kt`, and the matching `VmSettings` fields and settings UI).
  Not taken: the 3D firmware library and the Android 8.x / Treble work.
- **2026-10-12** (second merge from the same fork): the VM screen theme editor. Added
  `app/src/main/java/app/aemu/core/VmTheme.kt` and `app/src/main/java/app/aemu/ui/ThemeSettings.kt`; the glyph
  sets, colours and press feedback in `HoloNavigation.kt`; the theme hooks in `VmActivity.kt`
  (bar, frame picture, rounded screen corners) and `AppSettingsActivity.kt` (the theme row replaces the navbar
  style switch); the `holoNavbar` flag in `AppPrefs.kt`; the `th_*` and `as_navbar_holo` strings
  (en, pt-BR, pt-PT). Not taken: the 3D firmware library and the other Super Plus changes.

- **2026-10-14**: raw NAND partition dumps (`mtd0.img`, `mtd1.img`, ... as found in HTC Sooner firmware). Added
  `app/src/main/java/app/aemu/importer/NandDump.kt`; `Importer.kt` (`importMtdDump`, hooks in `handle()` and the 7z
  loop); `Yaffs2Reader.kt` (the 2048+64 "sector row" spare layout); `BootImage.kt` (kernel with an appended gzip
  ramdisk, no `ANDROID!` header).

- **2026-10-23**: Android-x86 ISO images (live CD / installer `.iso`, also Bliss OS, PrimeOS ...). Added
  `app/src/main/java/app/aemu/importer/Iso9660.kt` (read-only ISO 9660 / Rock Ridge reader) and
  `app/src/test/java/app/aemu/importer/Iso9660Test.kt`; `Importer.kt` (`importIso`, the ISO probe in `handle()`); the
  `imp_iso_no_system` string; `docs/import-format-support.md`, `docs/x86-guest.md` and the README feature list.

**Unresolved source-provenance gap:** this checkout contains inherited prebuilt
engine binaries for which matching source, patches and build instructions have
not been located or verified. The tagged checkout can rebuild the APK using
those prebuilts, but is not established as complete Corresponding Source for
every bundled component. This notice is not a claim of full GPL compliance;
publishing notices or hashes does not remedy missing required source.

- **2026-10-24**: raw Spreadtrum/Unisoc partition dumps whose images are numbered in partition-table order
  (`26.system.img`, `28.vendor.img`, `25.boot.img` ...): `PartitionNames.kt` ignores the numeric prefix (the vendor
  partition was never read, so the guest lacked the firmware's own /vendor HAL services and passthrough impls) and
  `PartitionNamesTest.kt` covers it; `TreeFixer.kt` keeps a 32-bit firmware's own allocator/keymaster service instead
  of the engine's stand-in host. Binary patches of the inherited 32-bit engine hosts (no source in this tree): the
  mangled name `configureRpcThreadpool` had length prefix 20 instead of 22 (allocator host for kernels 26/27, audio and
  sensors hosts for kernel 34), and the kernel-27 plain audio host now loads `android.hardware.audio@2.0-impl.so`
  instead of the MediaTek-only `-impl-mediatek` name. Not boot-tested.
- **2026-10-24 (2)**: the engine's 32-bit allocator host also had a wrong hand-written mangled name for
  `std::string` (missing one `E` after `char_traitsIc`; fixed in `native/allocsvc/allocator_service.cpp`, the shipped
  binary cannot be patched in place). On a 32-bit firmware `TreeFixer.kt` now puts the firmware's own allocator /
  keymaster service back when an earlier start replaced it with the engine's host.
- **2026-10-24 (3)**: the one-time restart of the system after the first boot (past the setup wizard) now happens only
  when "Skip setup wizard" is switched on, and that setting is offered for every release from API 16 up (it was
  hidden above API 25).
- **2026-10-28**: the Google TV Streamer Pro (`kirkwoodpro`) boot patch of 2026-10-25 is removed (`LockSettingsBlobPatch.kt`, its
  test and `TreeFixer.lockSettingsBlobGuard()`; the dex reading helpers the Watchdog patch shares with it moved to
  `DexTools.kt`). It hid the symptom (`SyntheticPasswordCrypto.createBlob` failing in `KeyStore.setEntry`, then zygote exit 137)
  and not the cause: the 32-bit software keymaster HAL crashes inside `importKey` (exit 139) when its libraries are of two
  releases, because `libkeymaster_portable` calls virtual methods of objects `libsoftkeymasterdevice` builds and the vtable
  slots differ (the backtrace ends in `PureSoftKeymasterContext::~PureSoftKeymasterContext()` called from
  `SymmetricKeyFactory::ImportKey`). `KeymasterLibs.kt` brought missing libraries over one by one, so a firmware that has part of
  the family in `/vendor/lib` ended up with a mixture; it now makes the whole family the platform's copy (the firmware's files
  are kept in `system/.aemu-parked`) and logs where each member comes from. `TreeFixer.systemWatchdogGuard()` puts back the stock
  `services.jar` when the one in the tree was patched by the removed code.
- **2026-10-30**: recovery embedded in the kernel (early Samsung style, Galaxy S GT-I9000 and its generation). The kernel's
  built-in initramfs holds Android's `init.rc` and the 3e recovery (`/sbin/recovery`, `/res`, `/recovery.rc`) in one cpio, and
  `/init` picks one by the `bootmode=` command-line argument; there is no recovery partition in the Odin package. When the
  firmware brings no recovery image, `Importer.kt` now installs the boot ramdisk as the recovery too
  (`RecoveryImage.isEmbedded` / `installEmbedded`; a ramdisk with `/sbin/recovery` and no zygote is still a plain recovery
  image). `RecoveryImage` also reads `/res/recovery.fstab` and accepts `rfs` volumes. Tested by `RecoveryEmbeddedTest.kt`.
  Not boot-tested in the app.
- **2026-10-30 (2)**: a recovery that exits with code 159 (SIGSYS, killed by Android's app sandbox in a system call it does
  not allow) switches `run/recovery.strace` on, so the next try writes `run/recovery.trace`, and its tail goes into
  `run/recovery-last.log` (`GuestVm.kt`).
- **2026-11-07**: two boot failures fixed (not boot-tested on a phone).
  1. Android 12L (API 32) runs on kernel 31, whose runner (`native/guest64/31/run64.c`) did not translate `SO_PEERCRED`
     (kernels 33+ do). The 32-bit zygote therefore saw system_server as the app's uid and died with "Only system UID is allowed
     to connect to Zygote" (`zygote_secondary exited (code 0)`). The translation block of kernel 33 is now in kernel 31;
     `libaemu64_31.so` is rebuilt from it.
  2. Android 14 (kernel 34): the engine's audio service registered HAL 4.0 only, and 14's AudioFlinger found no usable
     version ("Found no HAL version", null deref in `AudioFlinger::onFirstRef`, audioserver exit 139, black screen). The
     engine's 4.0 implementation libraries are removed from `n64-34-own`, so the service registers 2.0 (its fallback), and the
     manifests of `n64-34-own` / `n64-34-gsi` declare audio and audio.effect 2.0.
- **2026-11-09**: several machines at once, in one window with tabs (written without a build or a phone: not compiled, not
  tested). Each machine runs in a process slot of its own (`:vm`, `:vm1`..`:vm3`, with `:binderN` / `:glN` helpers for the
  GB engine): `core/VmSlots.kt` (slot bookkeeping), `core/TabRegistry.kt` (the open tabs, shared between processes),
  `core/KeeperSlots.kt`, `ui/VmActivitySlots.kt`, `dev/lk/dhd/BinderSlot{1,2,3}.java`, `GlSlot{1,2,3}.java`, and the
  matching manifest entries. `Keeper.kt`, `LiveVmStatus.kt`, `VmStorageLease.kt` (one lock per slot; reset/import/export take
  all of them) and `GuestVm.kt` (`killLeftovers` now only ends the processes of its own machine) were made per slot. The
  library and every machine window share one task and one tab bar (`ui/TabBar.kt`): a small library tab, then one tab per
  open machine named with its first 10 characters and "..."; closing a tab asks whether to minimize (the tab goes, the
  machine keeps running) or shut down. `VmActivity.kt`, `MainActivity.kt`, `Home.kt`, `Library3D.kt`, `LibraryModel.kt` adapted;
  the VNC server takes the first free port from 5900.
- **2026-11-09**: two machines on one tab (split screen), on top of the multi-instance tabs (written without a build or a
  phone: not compiled, not tested). Pressing, holding and dragging a tab onto the machine's screen shows a preview of the half
  it will take (top, bottom, left or right, like snapping a window); dropping it there makes one tab of two machines, titled
  "2 tabs". Each machine keeps a window of its own (its own tab bar, navigation bar and menu button) and the two windows
  share the screen: the base window is made half of the screen, the other machine's window is a translucent overlay
  activity (`VmOverlayActivity*`, `Theme.AEmulator.Vm.Overlay`) on its other half, so the base window stays visible and
  running beneath it. `core/TabRegistry.kt` stores tabs of two machines (`base+overlay@side`) and re-fits every window when
  the list changes; `core/SplitLayout.kt` (geometry), `ui/SplitDrop.kt` (drag shadow and drop zones), `ui/TabBar.kt`,
  `ui/VmActivity.kt` and `AndroidManifest.xml` adapted. Closing a tab of two asks: separate, minimize both or shut down both.
- **2026-11-10**: fix for the split-screen tabs (not compiled, not tested): the tab bar's dialogs are a transparent window of
  their own over the whole screen (`ui/TabDialogActivity.kt`, `Theme.AEmulator.TabDialog`) instead of a dialog of one half,
  which the other half covered. The close button of a tab of two machines now asks to split it back into two tabs (nothing is
  closed), and the dialog goes away by itself when its tab changes.

## 2026-11-15: HTTP debugger

Added the HTTP debugger (`app/src/main/java/app/aemu/netdebug/`, `native/common/aemu_nethook.h`, `docs/http-debugger.md`) and
its hooks in `GuestVm`, `GuestRunner`, `DnsProxy`, `GuestImage`, the VM menu and settings, and the native engine's
runner (`native/guest64/*/run64.c`).


## Native archive library (native/archive), 2026-11-18

`libaemuarc.so` vendors unmodified decoder sources: zlib 1.3.1 (zlib license), bzip2 1.0.8 (bzip2 license), LZ4 1.10.0 library (BSD-2-Clause),
Zstandard 1.5.7 (BSD-3-Clause, chosen from BSD/GPLv2), Brotli 1.1.0 (MIT), and the 7-Zip 25.01 LZMA SDK `C/` directory (public domain, Igor Pavlov).
`native/archive/jni/jni.h` and `jni_md.h` are from OpenJDK (GPLv2 with Classpath Exception). The licenses are kept in `native/archive/third_party/*/`.

## 2026-11-19: board AIDL declarations on ColorOS 16.0.0 (API 37)

`core/TreeFixer.kt` (`restoreFirmwareAidlDeclarations`): the hwservicemanager gate is kept; ColorOS 16.0.0 on API 37 passes it
(`isColorOs16OnApi37`) but only the performance HAL declarations are restored (`COLOROS16_AIDL_ALLOWED`) (not compiled, not
tested). Restoring every board declaration there made system_server wait on services nothing serves until the watchdog
killed it.
- **2026-11-19**: CPU and GPU spoofing on the qemu engines. New `native/glid/`
  (`libaemuglid.so`, built with `native/glid/build-zig.sh`, no NDK): preloaded into the
  engine's GL servers, it answers GL_VENDOR / GL_RENDERER from the chip the VM reports
  (`app/src/main/java/app/aemu/core/GlIdentity.kt`, `GuestVm.kt`). `native/guestshim/aemushim.c`
  serves `/proc/cpuinfo` from the reported chip's file (`TreeFixer.kt`, `GuestRunner.kt`);
  `app/src/main/assets/engines/common/libaemushim.so` was rebuilt from it with
  `native/guestshim/build-zig.sh`.

## 2026-11-22: S-Pen input method

Emulated `sec_e-pen` digitizer (VM settings, opt-in) and a navigation-bar toggle that routes touches to it. Host side:
`core/VirtualInput.kt` (`SPenProtocol`), `core/InputService.kt`, `core/GuestVm.kt`, `core/GuestRunner.kt`, `ui/GuestScreen.kt`,
`ui/VmActivity.kt`, `ui/NavigationSettings.kt`. Guest side: `native/guestshim/vinput.h` (ARM and x86-32 shims) and every
`native/guest64/*/run64.c`.

## 2026-11-24: YAFFS2 page-only dumps

`importer/Yaffs2Reader.kt` reads spare-less (no OOB) NAND dumps through the YAFFS2 checkpoint (marker search, object records,
tnode chunk maps, chunk size / start chunk detection); tests in `Yaffs2ReaderTest.kt`, notes in `docs/yaffs2-import.md`.

## 2026-11-25: Xperia Play slider and gamepad input method

Opt-in setting shown only for an R800 machine, a navigation-bar button that slides the keypad out and in, and a floating gamepad.
Host side: `core/VirtualInput.kt` (`XperiaPlayPad`, `SliderProtocol`, policy), `core/InputService.kt`, `core/GuestVm.kt`,
`core/GuestImage.kt`, `core/TreeFixer.kt`, `ui/VirtualInputUi.kt`, `ui/VmActivity.kt`, `ui/NavigationSettings.kt`,
`ui/SettingsSheet.kt`, strings in `res/values/sunset_controls.xml`. Guest side: `native/guestshim/vinput.h` (switch device
`AEmulator Slider`); `libaemushim.so` of `common` and `common-x86` were rebuilt with `build-zig.sh` / `build-x86.sh` (the same
sources without this change rebuild bit-identical to the previous binaries). The native arm64 runners are not changed and the
feature is off there. The Kotlin app code was not compiled with Gradle and nothing was run on a device or in qemu (only
`VirtualInput.kt` and `XperiaPlayTest.kt` were compiled with a stand-alone kotlinc, and `tests/vinput-slider-ioctl.c` run on
the host); the strings exist in English only.


## 2026-11-25: Open GL bridge for the 32-bit engines

ARM firmware of every released Android (1.0 - 7.x, not pre-1.0 builds) on the KK and GB engines draws through the open GPU bridge
(`native/glbridge`, served by `GlHost`) instead of the closed `glserverd` / `libGLES.so` / `libGLES_dhd.so` pair; x86 firmware on the KK
engine already did and now shares the same `egl.cfg` rule. A file `glclosed` in the image's directory puts one machine back on the closed
driver. Host side: `core/OpenGl.kt` (new), `core/TreeFixer.kt` (`eglConfig`), `core/GuestVm.kt` (`openBridge`, no `glserverd` for these
machines and none for the 32-bit programs of a kernel whose `gpuBridge32Open` is set). Guest side: `native/glbridge/guest.c` now reads the
window's call table by `common.version` (2.0 - 4.1: `dequeueBuffer` / `lockBuffer` / `queueBuffer` slots, no fences, as AOSP's libagl; before,
the 4.2+ slots were called and are empty there), and handles the `egl_native_window_t` of 1.0 - 1.6 (`bridge_swap_egl`; the driver is installed
as `libagl.so`, the original kept as `libagl.so.aemu-sw`); `poll` and `prctl` are weak imports. Analysis of the AOSP sources it is based on,
and the list of what is not verified, in `docs/open-gl-bridge.md`; test `OpenGlTest.kt`.

The two drivers are **not part of this change**: `engines/kk/libGLES_aemu.so` (armv7) and `engines/common-x86_64/system#lib#egl#libGLES_aemu.so`
(i386, the x86-kk one) have to be rebuilt from the new `guest.c` with `native/glbridge/build32-zig.sh` and `build-x86-zig.sh i386`; the
binaries in the shipped asset directory are the previous ones until then. The Kotlin app code was not compiled with Gradle and nothing was
run on a device or in qemu (only the two drivers were built, not loaded in a guest); 1.0 / 1.1 / 1.5 are taken from the 1.6 sources.

- **2026-11-29**: XAPK / APKS / APKM support in VM menu › Install APK, and working split-APK installs in Install app from
  phone. Added `app/src/main/java/app/aemu/core/SplitApk.kt` (binary-manifest reader, split classification, choice of the
  splits that fit the guest's ABIs and density) and `core/ApkInstaller.kt` (bundle reading, staging in the shared card,
  install through a `pm install-create` / `install-write` / `install-commit` session, XAPK game data copied to
  `Android/obb` and `Android/data`); `ui/VmActivity.kt` (`installApk`, `installHostApp` now call `ApkInstaller`); new strings
  in `res/values*/strings_install_app.xml` (English, Russian, Simplified Chinese; other languages fall back to English).
  The old host-app install ran `pm install-multiple`, which is not a `pm` command (adb's client builds it from the session
  calls), so it always fell back to the base APK alone and reported `INSTALL_FAILED_MISSING_SPLIT`. The Kotlin code was not
  compiled with Gradle and nothing was run on a device or in qemu; the manifest reader and the split choice were checked
  with a Python port against generated manifests, and the session script in dash and bash with a stub `pm`.

- **2026-11-29**: Android 17 runner (`native/guest64/37/run64.c`, rebuilt `app/src/main/jniLibs/arm64-v8a/libaemu64_37.so` with
  `sh native/guest64/build-zig.sh 37`; the same change is in the runners of 10, 11, 12, 13, 14, 15 and 16, `native/guest64/{29,30,31,33,34,35,36}/run64.c`): Chrome's sandboxed processes and WebView's isolated renderers were killed at start
  (`ActivityManager: Bad startResult PID ... with actual UID 10592 (expected UID 90001)`, then "Force stopping ... start failure").
  `young_zygote_child` looked for "zygote" only in the first 40 bytes of the parent's command line; the Rust zygote (`zygote_next`)
  and the app zygote forked from it are started through this runner, so their command line begins with the host path of
  `libaemu64_37.so` and the word comes after it: the child got no wait for the ids it leaves at `setresuid()`, and
  `/proc/<pid>/status` showed the phone's uid. Now the whole command line is searched, the wait no longer stalls when the child's
  ids equal its parent's, and the window is 5 s (child younger than 10 s) instead of 3 s (younger than 3 s). One line per wait
  (`ids-wait pid=... zygote=... steps=... ids=yes|NONE`, at most 150 a boot) goes to `dev/aemu-xattr.log` in the log bundle. Not run on
  a device or in qemu: the unmodified source was built first and is byte-identical to the shipped binary; the changed one only built.

- **2026-11-30**: lock screen options and credential saving on the native engine. Two gaps, one report: "the lock screen
  settings show only Swipe and None". (1) The picker: Settings of 10+ hides PIN, pattern and password when the device
  declares no `android.software.secure_lock_screen` feature (`ChooseLockGenericController.isScreenLockVisible` ->
  `LockPatternUtils.hasSecureLockScreen` -> `PackageManager.hasSystemFeature`, read once by `LockSettingsService` at its
  start). ROMs that carry no declaration (several vendor and TV builds) showed exactly Swipe and None, on every release
  from 10 to 17. `core/TreeFixer.kt` now writes `system/etc/permissions/aemu-secure-lock.xml` declaring the feature for
  api 29+ and deletes it when the firmware declares it itself (a `<feature name=...>` in any etc/permissions xml of
  system, vendor, odm, product or system_ext). 9 and below ask no such question (checked against the Settings sources of
  5.0, 6.0, 7.1, 8.0, 9.0). (2) Saving: gatekeeperd lost its software fallback when the HAL became HIDL in 8.0, so the
  hardware module the HIDL passthrough opens had to exist or every enroll/verify died ("Unable to open GateKeeper HAL",
  no `android.service.gatekeeper.IGateKeeperService`, Settings throws "Failed to create gatekeeper"). 8.0 - 17 had no
  module the loader would find: `gatekeeper.default.so` of kernel 28 (2026-11-21) is now built into every kernel from 26
  up — `app/src/main/assets/engines/n64-{26,27,29,30,31,33,34,35,36,37}/vendor#lib{,64}#hw#gatekeeper.default.so`, the
  same `native/guest64/28/gatekeeper_default.c` unchanged, byte-identical to the 28 pair (`sh
  native/guest64/build-gatekeeper-zig.sh <tag>` now builds any tag; kernel 28's own pair is untouched). 6.0 - 7.1 keep
  gatekeeperd's built-in software GateKeeper ("falling back to software GateKeeper", verified in the 6.0 gatekeeperd
  source) and need nothing. `core/TreeFixer.kt` also sets a Treble tree's board gatekeeper modules
  (`gatekeeper.<board>.so`, the TEE ones libhardware picks over "default" through ro.board.platform) aside in
  `vendor/lib(64)/hw` and `odm/lib(64)/hw`, like its keystore ones, so the loader falls back to the software module.
  5.0/5.1 are left as they are: their gatekeeper handle layout (uint32 version) and verify signature differ from 6.0's
  and could not be verified against a reachable 5.0 source, so no module is shipped there. Known remaining gap, not
  fixed here: a GSI tree (no firmware vendor side) has no gatekeeper HIDL service program to load any module, so
  enroll/verify needs the engine to ship the service binary (an AOSP build, not a zig one). The Kotlin code was not
  compiled with Gradle and nothing was run on a device or in qemu; the gatekeeper module was verified by rebuilding
  kernel 28 from the unmodified source (byte-identical to the shipped pair) before building the new pairs.

