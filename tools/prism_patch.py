#!/usr/bin/env python3
# PRISM DIAGNOSTIC + FIX (2026-12-12): applied to native/guest64/29/run64.c at CI build time.
#
# Part 1 (diagnostic): on Meta Horizon trees ~19 services died with SIGSEGV and NO crash
# report, even with AEMU64_CRASH=1 forced on. The fatal handlers installed late (after ELF
# loading) and without SA_ONSTACK. Install them with an alt stack as soon as g_crash is
# known, and mark startup stages in the crash log.
#
# Part 2 (the fix): with part 1, every 139 reported the same pc: the BSS-tail memset in
# load_elf. Meta hollywood binaries carry a pure-BSS PT_LOAD (filesz == 0, e.g.
# hwservicemanager vaddr 0x196c0 memsz 0x248). load_elf never mapped its partial first
# page (reservation is PROT_NONE, anon mmap starts at UP(fe)), so memset(fe, ...) faulted
# inside the runner before any guest code ran. mprotect the BSS range first.
import pathlib
import re

p = pathlib.Path("native/guest64/29/run64.c")
s = p.read_text()

if "prism_early_handlers" not in s:
    helper = r'''
// PRISM DIAGNOSTIC (2026-12-12): see tools/prism_patch.py
static char prism_altstack[65536];
static void prism_marker(const char *what, const char *prog) {
    char lp[600];
    memcpy(lp, g_root, g_rootlen); memcpy(lp + g_rootlen, "/dev/aemu_crash.log", 20);
    int fd = (int)S4(NR_openat, AT_FDCWD, lp, 02101 /*O_WRONLY|O_CREAT|O_APPEND*/, 0600);
    if (fd < 0) return;
    S3(NR_write, fd, "aemu64: prism-marker ", 21);
    S3(NR_write, fd, what, slen(what));
    S3(NR_write, fd, " ", 1);
    S3(NR_write, fd, prog, slen(prog));
    S3(NR_write, fd, "\n", 1);
    S1(NR_close, fd);
}
static void prism_early_handlers(const char *prog) {
    struct { void *ss_sp; int ss_flags; u64 ss_size; } ss = { prism_altstack, 0, sizeof prism_altstack };
    S2(132 /*NR_sigaltstack*/, &ss, 0);
    struct { void *h; u64 flags; void *restorer; u64 mask; } ca = { (void *)fatal_relay, 4 /*SA_SIGINFO*/ | 0x40000000 /*SA_NODEFER*/ | 0x08000000 /*SA_ONSTACK*/, 0, 0 };
    static const int fatal[] = { 11, 7, 4, 6, 8 };
    for (int i = 0; i < 5; i++) S4(NR_rt_sigaction, fatal[i], &ca, 0, 8);
    prism_marker("start", prog);
}

'''
    anchor = 'static void fatal_relay(int sig, void *info, void *uc) {'
    assert s.count(anchor) == 1, "fatal_relay anchor"
    s = s.replace(anchor, helper + anchor)

    old = '    g_crash = env_get(envp, "AEMU64_CRASH") != 0;'
    assert s.count(old) == 1, "g_crash anchor"
    s = s.replace(old, old + '\n    if (g_crash) prism_early_handlers(argv[2]);   // PRISM DIAGNOSTIC')

    old = '    enter_guest((void *)entry, top);'
    assert s.count(old) == 1, "enter_guest anchor"
    s = s.replace(old, '    if (g_crash) prism_marker("entry", g_exe);   // PRISM DIAGNOSTIC\n' + old)

    old = 'struct { void *h; u64 flags; void *restorer; u64 mask; } ca = { (void *)fatal_relay, 4 /*SA_SIGINFO*/ | 0x40000000 /*SA_NODEFER*/, 0, 0 };'
    assert s.count(old) == 1, "late handler anchor"
    s = s.replace(old, 'struct { void *h; u64 flags; void *restorer; u64 mask; } ca = { (void *)fatal_relay, 4 /*SA_SIGINFO*/ | 0x40000000 /*SA_NODEFER*/ | 0x08000000 /*SA_ONSTACK, PRISM DIAGNOSTIC*/, 0, 0 };')
    print("prism patch part 1 applied")

if "PRISM FIX" not in s:
    old = """        if (ph[i].memsz > ph[i].filesz) {
            if ((prot & 2) && UP(fe) > fe) memset((void *)fe, 0, UP(fe) - fe);
            if (me > UP(fe)) S6(NR_mmap, UP(fe), me - UP(fe), prot, 0x32, -1, 0);
        }"""
    new = """        if (ph[i].memsz > ph[i].filesz) {
            // PRISM FIX (2026-12-12): a pure-BSS PT_LOAD (filesz == 0; Meta hollywood binaries
            // have one) never got its partial first page mapped: the reservation is PROT_NONE
            // and the anon mmap below starts at UP(fe), so the tail memset faulted inside the
            // runner before guest code ran (the mass silent 139). mprotect the BSS range
            // first; keeps any previous segment tail sharing the first page.
            if (!ph[i].filesz) S3(NR_mprotect, DN(fe), me - DN(fe), prot);
            if ((prot & 2) && UP(fe) > fe) memset((void *)fe, 0, UP(fe) - fe);
            if (me > UP(fe)) S6(NR_mmap, UP(fe), me - UP(fe), prot, 0x32, -1, 0);
        }"""
    assert s.count(old) == 1, "load_elf BSS anchor"
    s = s.replace(old, new)
    print("prism patch part 2 (BSS fix) applied")

p.write_text(s)

if "zoneinfo_open" not in s:
    fn = r'''
// PRISM FIX (2026-12-12): /proc/zoneinfo fake. Guest /proc opens pass through to the host,
// where modern Android denies app-domain zoneinfo reads; system_server then dies in
// ActivityManagerService construction ("SysMemInfo read failed" from getZoneWatermarks).
static long zoneinfo_open(void) {
    static char out[1024];
    u64 ram = 2097152;   // kB, default 2 GiB
    if (g_rootlen <= 400) {
        char p[512], d[24];
        memcpy(p, g_root, g_rootlen); memcpy(p + g_rootlen, "/dev/.aemu-ram", 15);
        long fd = S4(NR_openat, AT_FDCWD, p, 02000000, 0);
        if (fd >= 0) { long n = S3(NR_read, fd, d, sizeof d - 1); S1(NR_close, fd); if (n > 0) { d[n] = 0; u64 r = atou(d); if (r) ram = r; } }
    }
    u64 pages = ram / 4, mn = pages / 256 + 16, lo = mn * 5 / 4, hi = mn * 3 / 2, o = 0;
    char nb[24]; char *t; const char *a;
    a = "Node 0, zone   Normal\n  pages free     "; memcpy(out + o, a, slen(a)); o += slen(a);
    t = utoa(pages / 2, nb + sizeof nb); memcpy(out + o, t, slen(t)); o += slen(t);
    a = "\n        min      "; memcpy(out + o, a, slen(a)); o += slen(a);
    t = utoa(mn, nb + sizeof nb); memcpy(out + o, t, slen(t)); o += slen(t);
    a = "\n        low      "; memcpy(out + o, a, slen(a)); o += slen(a);
    t = utoa(lo, nb + sizeof nb); memcpy(out + o, t, slen(t)); o += slen(t);
    a = "\n        high     "; memcpy(out + o, a, slen(a)); o += slen(a);
    t = utoa(hi, nb + sizeof nb); memcpy(out + o, t, slen(t)); o += slen(t);
    a = "\n  protection: (0, 0, 0)\n"; memcpy(out + o, a, slen(a)); o += slen(a);
    return fake_memfile("aemu-zoneinfo", out, o);
}

'''
    anchor = 'static long meminfo_open(void) {'
    assert s.count(anchor) == 1, "meminfo_open anchor"
    s = s.replace(anchor, fn + anchor)
    old = '            if (seq(P(1), "/proc/meminfo")) { long r = meminfo_open(); if (r >= 0) return r; }'
    assert s.count(old) == 1, "meminfo intercept anchor"
    s = s.replace(old, old + '\n            if (seq(P(1), "/proc/zoneinfo")) { long r = zoneinfo_open(); if (r >= 0) return r; }   // PRISM FIX')
    p.write_text(s)
    print("prism patch part 3 (zoneinfo) applied")

if "g_crash_noexit" not in s:
    old = "static void fatal_relay(int sig, void *info, void *uc);"
    assert s.count(old) == 1, "fatal_relay decl anchor"
    s = s.replace(old, "static int g_crash_noexit;   // PRISM FIX: report without exiting (ART implicit null checks)\nstatic int g_crash_reports;\n" + old)
    old = "    S1(NR_exit_group, 128 + sig);"
    assert s.count(old) == 1, "on_crash exit anchor"
    s = s.replace(old, "    if (!g_crash_noexit) S1(NR_exit_group, 128 + sig);")
    old = """    if (g_crash) {
        on_crash(sig, info, uc);
        return;
    }"""
    assert s.count(old) == 1, "fatal_relay g_crash anchor"
    new = """    if (g_crash) {
        // PRISM FIX (2026-12-12): report, but still deliver to the guest's own handler.
        // ART relies on SIGSEGV for implicit null checks; swallowing it kills system_server.
        void (*gh)(int, void *, void *) = g_fatal[sig & 31];
        if (g_crash_reports < 50) { g_crash_reports++; g_crash_noexit = 1; on_crash(sig, info, uc); g_crash_noexit = 0; }
        if ((u64)gh > 1) { gh(sig, info, uc); if (g_is32) *(u64 *)((char *)uc + 40) &= ~SYSBIT; return; }
        S1(NR_exit_group, 128 + sig);
        return;
    }"""
    s = s.replace(old, new)
    p.write_text(s)
    print("prism patch part 4 (ART null-check delivery) applied")

if "sig == 11 && (u64)gh" not in s:
    old = "        if ((u64)gh > 1) { gh(sig, info, uc); if (g_is32) *(u64 *)((char *)uc + 40) &= ~SYSBIT; return; }"
    assert s.count(old) == 1, "deliver anchor"
    # PRISM FIX (2026-12-12): only SIGSEGV goes to the guest handler (ART implicit null checks).
    # SIGABRT delivered to bionic's handler loops instead of dying: seven HALs spun at ~85% CPU.
    s = s.replace(old, "        if (sig == 11 && (u64)gh > 1) { gh(sig, info, uc); if (g_is32) *(u64 *)((char *)uc + 40) &= ~SYSBIT; return; }")
    p.write_text(s)
    print("prism patch part 5 (SIGABRT exits) applied")

# retrigger CI (2026-12-12: build 6 push produced no visible run)

if "implicit null check: deliver untouched" not in s:
    old = """        void (*gh)(int, void *, void *) = g_fatal[sig & 31];
        if (g_crash_reports < 50)"""
    assert s.count(old) == 1, "gh anchor"
    new = """        void (*gh)(int, void *, void *) = g_fatal[sig & 31];
        // PRISM FIX (2026-12-12): implicit null check: deliver untouched, no report first.
        // Reporting in signal context (maps walk, file I/O) breaks ART's conversion to NPE:
        // system_server died signal 11 on the batterystats worker null deref in build 6.
        if (sig == 11 && (u64)gh > 1 && *(u64 *)((char *)info + 16) < 4096) {
            gh(sig, info, uc); if (g_is32) *(u64 *)((char *)uc + 40) &= ~SYSBIT; return;
        }
        if (g_crash_reports < 50)"""
    s = s.replace(old, new)
    p.write_text(s)
    print("prism patch part 6 (silent null-check delivery) applied")

# --- part 7: TreeFixer.kt VINTF composer fragment conflict ---
tf_path = pathlib.Path("app/src/main/java/app/aemu/core/TreeFixer.kt")
if tf_path.is_file():
    t = tf_path.read_text()
    if "prismFixVintf" not in t:
        old = "        installRadioHal()\n    }"
        assert t.count(old) == 1, "fixup tail anchor"
        t = t.replace(old, "        installRadioHal()\n        prismFixVintf()\n    }")
        fn = '''
    // PRISM FIX (2026-12-12): hollywood's vendor.qti.hardware.display.composer fragment declares
    // android.hardware.graphics.composer@2.3, conflicting with the device manifest's @2.1.
    // hwservicemanager then fails to load the device manifest at all ("Cannot add manifest
    // fragment ... has a conflict"), every getTransport misses, SurfaceFlinger aborts with
    // "failed to get hwcomposer service" and system_server hangs in LightsService.
    // Park fragments that redeclare android.hardware.graphics.composer; manifest.xml keeps @2.1.
    private fun prismFixVintf() {
        if (img.api < 29 || !kernel.treble) return
        // Build 8 parked the composer fragment and the conflict moved to power@1.3: manifest
        // load aborts at the first conflicting fragment, and hollywood has several (power,
        // sensors, mapper, allocator...). Park every fragment redeclaring a HAL the monolithic
        // device manifest already declares; the manifest entry keeps lookups resolving.
        val monolithicNames = HashSet<String>()
        for (rel in listOf("vendor/etc/vintf/manifest.xml", "system/vendor/etc/vintf/manifest.xml")) {
            val mf = File(root, rel)
            if (mf.isFile) runCatching {
                manifestHalBlock.findAll(mf.readText()).forEach { b ->
                    manifestHalName.find(b.value)?.groupValues?.get(1)?.let { monolithicNames += it }
                }
            }
        }
        if (monolithicNames.isEmpty()) return
        for (dir in listOf("vendor/etc/vintf/manifest", "system/vendor/etc/vintf/manifest")) {
            val d = File(root, dir)
            d.listFiles().orEmpty().filter { it.isFile && it.name.endsWith(".xml") }.forEach { f ->
                runCatching {
                    val text = f.readText()
                    val redeclares = manifestHalBlock.findAll(text).any { b ->
                        manifestHalName.find(b.value)?.groupValues?.get(1) in monolithicNames
                    }
                    if (redeclares) {
                        val parked = File(root, "system/.aemu-parked/" + (dir + "/" + f.name).replace('/', '#'))
                        parked.parentFile?.mkdirs()
                        if (!parked.isFile) f.copyTo(parked)
                        f.delete()
                        log("vintf: parked conflicting fragment ${f.name} (Prism)")
                    }
                }.onFailure { log("vintf: composer fragment check failed for ${f.name}: ${it.message}") }
            }
        }
    }

'''
        anchor = "    private val RADIO_HAL_ASSET"
        assert t.count(anchor) == 1, "radio asset anchor"
        t = t.replace(anchor, fn + anchor)
        tf_path.write_text(t)
        print("prism patch part 7 (VINTF composer fragment) applied")

# retrigger CI (2026-12-12: two runs raced, prism8 asset clobbered prism9)

# ---- part 8: virtual display in hwcomposer (Meta SurfaceFlinger allocates one at init
# and asserts when getMaxVirtualDisplayCount()==0: "allocateVirtualDisplay: No remaining
# virtual displays" -> Assertion failed: !displayId.has_value(), build 9 logcat).
# Minimal: one virtual display, id 1, sharing the physical display's code paths.
hwc_path = pathlib.Path("native/hwcomposer/hwcomposer.c")
if hwc_path.is_file():
    t = hwc_path.read_text()
    if "prism-virtual-display" not in t:
        reps = [
            ("#define CHK_DISPLAY(d) do { if ((d) != 0) return HWC2_ERROR_BAD_DISPLAY; } while (0)",
             "#define CHK_DISPLAY(d) do { if ((d) != 0 && (d) != 1) return HWC2_ERROR_BAD_DISPLAY; } while (0) /* prism-virtual-display */"),
            ("""static int32_t h_createVirtualDisplay(hwc2_device_t *dev, uint32_t w, uint32_t h, int32_t *f, hwc2_display_t *o) {
    (void)dev; (void)w; (void)h; (void)f; (void)o; return HWC2_ERROR_UNSUPPORTED;
}""",
             """static int32_t h_createVirtualDisplay(hwc2_device_t *dev, uint32_t w, uint32_t h, int32_t *f, hwc2_display_t *o) {
    (void)dev; (void)w; (void)h;
    if (f) *f = HAL_PIXEL_FORMAT_RGBA_8888;
    if (o) *o = 1;
    return HWC2_ERROR_NONE;
}"""),
            ("""static int32_t h_destroyVirtualDisplay(hwc2_device_t *dev, hwc2_display_t d) {
    (void)dev; (void)d; return HWC2_ERROR_BAD_DISPLAY;
}""",
             """static int32_t h_destroyVirtualDisplay(hwc2_device_t *dev, hwc2_display_t d) {
    (void)dev; return d == 1 ? HWC2_ERROR_NONE : HWC2_ERROR_BAD_DISPLAY;
}"""),
            ("static uint32_t h_getMaxVirtualDisplayCount(hwc2_device_t *dev) { (void)dev; return 0; }",
             "static uint32_t h_getMaxVirtualDisplayCount(hwc2_device_t *dev) { (void)dev; return 1; }"),
            ("if (t) *t = HWC2_DISPLAY_TYPE_PHYSICAL;",
             "if (t) *t = d == 1 ? HWC2_DISPLAY_TYPE_VIRTUAL : HWC2_DISPLAY_TYPE_PHYSICAL;"),
            ("(void)dev; (void)b; (void)f; return d == 0 ? HWC2_ERROR_UNSUPPORTED : HWC2_ERROR_BAD_DISPLAY;",
             "(void)dev; (void)b; (void)f; return d == 1 ? HWC2_ERROR_NONE : (d == 0 ? HWC2_ERROR_UNSUPPORTED : HWC2_ERROR_BAD_DISPLAY);"),
        ]
        for old, new in reps:
            assert t.count(old) == 1, f"hwcomposer anchor missing: {old[:60]}"
            t = t.replace(old, new)
        hwc_path.write_text(t)
        print("prism patch part 8 (hwcomposer virtual display) applied")

# ---- part 8b: rebuild hwcomposer.default.so for n64-29 in build.sh (prebuilt asset
# otherwise ships unchanged). Stub libhardware.so for the hw_get_module import.
buildsh_path = pathlib.Path("native/guest64/build.sh")
if buildsh_path.is_file():
    t = buildsh_path.read_text()
    if "prism-hwcomposer" not in t:
        t += '''
# prism-hwcomposer: rebuild hwcomposer.default.so (virtual-display patch) into the n64-29 assets
if [ "$TAG" = "29" ]; then
  STUB=$(mktemp -d)
  echo 'void hw_get_module(void) {}' > "$STUB/hw.c"
  "$BIN/clang" --target=aarch64-linux-android29 -fPIC -shared -nostdlib -Wl,-soname,libhardware.so -o "$STUB/libhardware.so" "$STUB/hw.c" || exit 1
  "$BIN/clang" --target=aarch64-linux-android29 -O2 -fPIC -shared -fvisibility=hidden -fno-stack-protector \\
    -fno-exceptions -fno-unwind-tables -fno-asynchronous-unwind-tables -I../../x86_64/inc \\
    -Wl,--build-id=none -Wl,-z,norelro -Wl,-soname,hwcomposer.default.so \\
    -o "../../../app/src/main/assets/engines/n64-29/vendor#lib64#hw#hwcomposer.default.so" \\
    ../../hwcomposer/hwcomposer.c -L"$STUB" -lhardware -llog || exit 1
  "$BIN/llvm-strip" "../../../app/src/main/assets/engines/n64-29/vendor#lib64#hw#hwcomposer.default.so" 2>/dev/null || true
  rm -rf "$STUB"
fi
'''
        buildsh_path.write_text(t)
        print("prism patch part 8b (build.sh hwcomposer) applied")

# ---- part 9: version suffix (single-commit builds: two commits race two CI runs
# publishing to the same release tag, earlier run can clobber the newer asset)
gradle_path = pathlib.Path("app/build.gradle.kts")
if gradle_path.is_file():
    t = gradle_path.read_text()
    t2 = re.sub(r'versionNameSuffix = "-prism\d+"', 'versionNameSuffix = "-prism10"', t)
    if t2 != t:
        gradle_path.write_text(t2)
        print("prism patch part 9 (version suffix -prism10) applied")

# ---- part 10: setrlimit/prlimit64 fake-success on EPERM. Zygote specialize sets
# RLIMIT_RTPRIO (14) to {49,49} for some apps (PermissionController, vralertservice);
# unprivileged host process gets EPERM, zygote JNI FatalError kills the app, and
# PermissionController never answering grantOrUpgradeDefaultRuntimePermissions
# fatals system_server (build 11). Same pattern as sched_setscheduler above.
run64_path = pathlib.Path("native/guest64/29/run64.c")
if run64_path.is_file():
    t = run64_path.read_text()
    if "prism-setrlimit" not in t:
        anchor = "119 /* sched_setscheduler */,"
        assert t.count(anchor) == 1, "trapped anchor"
        t = t.replace(anchor, anchor + " 164 /* setrlimit */, 261 /* prlimit64 */, // prism-setrlimit")
        anchor2 = """    case 119: {                                 // sched_setscheduler: a real-time class needs CAP_SYS_NICE; bionic of 10
        long r = S3(nr, a[0], a[1], a[2]);      // fails pthread_create on a refusal (the timer threads of the Bluetooth
        return r == -1 /*EPERM*/ ? 0 : r;       // stack), so the thread stays in its class and the call reads as done
    }"""
        assert t.count(anchor2) == 1, "sched handler anchor"
        t = t.replace(anchor2, anchor2 + """
    case 164: case 261: {                       // setrlimit/prlimit64: raising RLIMIT_RTPRIO/NICE needs privilege the
        long r = S4(nr, a[0], a[1], a[2], a[3]); // host app lacks; zygote FatalErrors on refusal (PermissionController)
        return r == -1 /*EPERM*/ ? 0 : r;
    }""")
        run64_path.write_text(t)
        print("prism patch part 10 (setrlimit EPERM fake) applied")

# ---- part 11: never let vsync turn off. Meta SF disables vsync (en=2) after bootanim
# (display treated as disconnected/doze in CAC logic), then never presents again:
# 6 presentDisplay total, black screen despite full boot (build 12). Keep the
# software vsync thread running so SF keeps invalidating/presenting.
hwc_path = pathlib.Path("native/hwcomposer/hwcomposer.c")
if hwc_path.is_file():
    t = hwc_path.read_text()
    if "prism-vsync-always" not in t:
        old = "    pthread_mutex_lock(&g_lock); g_vsync_on = (e == HWC2_VSYNC_ENABLE); pthread_mutex_unlock(&g_lock);"
        assert t.count(old) == 1, "vsync anchor"
        t = t.replace(old, "    pthread_mutex_lock(&g_lock); g_vsync_on = 1; pthread_mutex_unlock(&g_lock); /* prism-vsync-always */")
        hwc_path.write_text(t)
        print("prism patch part 11 (vsync always on) applied")

# ---- part 12: plant OOBE-complete settings every boot (Sans's adb set, 2026-12-13).
# Guest has no Meta account; sign-in spam spins until OOM. TreeFixer edits the
# settings XMLs under data/system/users/0/ before boot.
tf_path = pathlib.Path("app/src/main/java/app/aemu/core/TreeFixer.kt")
if tf_path.is_file():
    t = tf_path.read_text()
    if "prismFixSettings" not in t:
        old = "        prismFixVintf()\n    }"
        assert t.count(old) == 1, "settings call anchor"
        t = t.replace(old, "        prismFixVintf()\n        prismFixSettings()\n    }")
        fn = '''
    private fun prismFixSettings() {
        val wants = listOf(
            "settings_global.xml" to listOf("device_provisioned" to "1", "setup_wizard_has_run" to "1"),
            "settings_secure.xml" to listOf("user_setup_complete" to "1", "has_wizard_completed" to "1"),
            // SETUP_WIZARD_HAS_RUN is a Settings.System constant in AOSP; the
            // global copy above is the common adb recipe (GMS may read that
            // one). Plant both namespaces so neither reader misses it.
            "settings_system.xml" to listOf("setup_wizard_has_run" to "1")
        )
        for ((file, kv) in wants) {
            val f = File(root, "data/system/users/0/" + file)
            if (!f.isFile) { log("prism settings: no " + file + " yet"); continue }
            var x = f.readText()
            for ((k, v) in kv) {
                val re = Regex("(<setting[^>]*name=\\"" + k + "\\"[^>]*value=\\")[^\\"]*(\\")")
                x = if (re.containsMatchIn(x)) re.replace(x, "$1" + v + "$2")
                    else x.replace("</settings>", "    <setting id=\\"9" + k.hashCode().mod(89999) + "\\" name=\\"" + k + "\\" value=\\"" + v + "\\" package=\\"android\\" defaultValue=\\"" + v + "\\" defaultSysSet=\\"true\\" />\\n</settings>")
            }
            f.writeText(x)
            log("prism settings planted in " + file)
        }
    }
'''
        idx = t.rfind("\n}")
        assert idx > 0, "class end anchor"
        t = t[:idx] + fn + t[idx:]
        tf_path.write_text(t)
        print("prism patch part 12 (OOBE settings) applied")

# ---- part 13: force fb0 copy path (direct GL present shows black: host buffer never
# written by SwiftShader bootanim; fb0 saw no non-black pixel in 120s, build 14).
hwc_path = pathlib.Path("native/hwcomposer/hwcomposer.c")
if hwc_path.is_file():
    t = hwc_path.read_text()
    if "prism-fb-copy" not in t:
        old = "    if (direct_present(h)) { if (g_frames < 3) LOGI(\"direct: frame shown by the host\"); g_frames++; return; }"
        assert t.count(old) == 1, "direct present anchor"
        t = t.replace(old, "    /* prism-fb-copy: direct present disabled, always copy guest pixels to fb0 */")
        hwc_path.write_text(t)
        print("prism patch part 13 (fb copy) applied")

# ---- part 14: fake HMD worn via headsetOverride props (proximity gate guess).
gv_path = pathlib.Path("app/src/main/java/app/aemu/core/GuestVm.kt")
if gv_path.is_file():
    t = gv_path.read_text()
    if "prism-hmd-worn" not in t:
        old = "        overrides[\"ro.aemu.host\"] = \"qemu-user\""
        assert t.count(old) == 1, "overrides anchor"
        t = t.replace(old, old + "\n        overrides[\"debug.meta.headsetOverride\"] = \"1\" // prism-hmd-worn\n        overrides[\"persist.meta.headsetOverride\"] = \"1\"\n        overrides[\"debug.oculus.headsetOverride\"] = \"1\"")
        gv_path.write_text(t)
        print("prism patch part 14 (hmd worn props) applied")

# ---- part 15: force debug.aemu.gl=2 (compositor on SwiftShader, fb0 copy visible).
# Build 15: fb0 has non-black pixels but host screen black - host waits for direct
# OP_PRESENT frames in mode 3, which carry black host buffers.
gv_path = pathlib.Path("app/src/main/java/app/aemu/core/GuestVm.kt")
if gv_path.is_file():
    t = gv_path.read_text()
    if "prism-gl2" not in t:
        old = "            overrides[\"ro.opengles.version\"]"
        assert t.count(old) == 1, "gl2 anchor"
        t = t.replace(old, "            overrides[\"debug.aemu.gl\"] = \"2\" // prism-gl2\n" + old)
        gv_path.write_text(t)
        print("prism patch part 15 (gl mode 2) applied")

# ---- part 16: OOBE props (vQuestOS OobeSkipper names) + no crash dialog.
# Build 16 death: app crash -> AppErrorDialog -> VrAlertDialog -> VrBase native
# init fail -> FATAL in system_server android.ui -> zygote 137 loop.
gv_path = pathlib.Path("app/src/main/java/app/aemu/core/GuestVm.kt")
if gv_path.is_file():
    t = gv_path.read_text()
    if "prism-oobe-props" not in t:
        old = "        overrides[\"debug.oculus.headsetOverride\"] = \"1\""
        assert t.count(old) == 1, "oobe props anchor"
        t = t.replace(old, old + "\n        overrides[\"persist.oculus.standalone_setup_wizard_complete\"] = \"1\" // prism-oobe-props\n        overrides[\"persist.sys.device_provisioned\"] = \"1\"\n        overrides[\"ro.oculus.device_provisioned\"] = \"1\"\n        overrides[\"persist.oculus.updater_enabled\"] = \"0\"")
        gv_path.write_text(t)
        print("prism patch part 16 (oobe props) applied")
tf_path = pathlib.Path("app/src/main/java/app/aemu/core/TreeFixer.kt")
if tf_path.is_file():
    t = tf_path.read_text()
    if "show_first_crash_dialog" not in t:
        old = '"setup_wizard_has_run" to "1"),'
        assert t.count(old) == 1, "crash dialog anchor"
        t = t.replace(old, '"setup_wizard_has_run" to "1", "show_first_crash_dialog" to "0"),')
        tf_path.write_text(t)
        print("prism patch part 16b (no crash dialog) applied")

# ---- part 17: VrLoadingActivity + crash-dialog settings everywhere.
tf_path = pathlib.Path("app/src/main/java/app/aemu/core/TreeFixer.kt")
if tf_path.is_file():
    t = tf_path.read_text()
    if t.count("show_first_crash_dialog") < 3:
        t = t.replace('"user_setup_complete" to "1", "has_wizard_completed" to "1")',
                      '"user_setup_complete" to "1", "has_wizard_completed" to "1", "show_first_crash_dialog" to "0")')
        t = t.replace('"settings_system.xml" to listOf("setup_wizard_has_run" to "1")',
                      '"settings_system.xml" to listOf("setup_wizard_has_run" to "1", "show_first_crash_dialog" to "0")')
        tf_path.write_text(t)
        print("prism patch part 17a (crash dialog all) applied")
vr_act = pathlib.Path("app/src/main/java/app/aemu/ui/VrLoadingActivity.kt")
if not vr_act.is_file():
    vr_act.write_text('''package app.aemu.ui

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

// Prism VR bridge scaffold (2026-12-13): immersive entry point on Quest.
// Loading circle + booting seconds; guest eye buffers land here next.
class VrLoadingActivity : Activity() {
    private var seconds = 0
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var label: TextView
    private val tick = object : Runnable {
        override fun run() {
            seconds++
            label.text = "Prism — booting hollywood v49\\n" + seconds + " s"
            handler.postDelayed(this, 1000)
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.BLACK)
        }
        root.addView(ProgressBar(this))
        label = TextView(this).apply {
            text = "Prism — booting hollywood v49\\n0 s"
            setTextColor(Color.WHITE)
            textSize = 24f
            gravity = Gravity.CENTER
        }
        root.addView(label)
        setContentView(root)
        handler.postDelayed(tick, 1000)
    }
    override fun onDestroy() {
        handler.removeCallbacks(tick)
        super.onDestroy()
    }
}
''')
    print("prism patch part 17b (VrLoadingActivity) applied")
mf_path = pathlib.Path("app/src/main/AndroidManifest.xml")
if mf_path.is_file():
    t = mf_path.read_text()
    if "VrLoadingActivity" not in t:
        anchor = '        <activity\n            android:name=".ui.AppSettingsActivity"'
        assert t.count(anchor) == 1, "manifest anchor"
        entry = '''        <activity
            android:name=".ui.VrLoadingActivity"
            android:exported="true"
            android:launchMode="singleTask">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="com.oculus.intent.category.VR" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

'''
        t = t.replace(anchor, entry + anchor)
        mf_path.write_text(t)
        print("prism patch part 17c (manifest VR) applied")
# retrigger build 18

# ---- part 18: VrLoadingActivity becomes the stereoscopic VM activity itself.
# Split-screen two-eye GLSurfaceView loading scene (same surface guest eye
# buffers will feed); manifest gains headtracking + supportedDevices.
vr_act = pathlib.Path("app/src/main/java/app/aemu/ui/VrLoadingActivity.kt")
vr_act.write_text('''package app.aemu.ui

import android.app.Activity
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.os.Bundle
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

// Prism stereoscopic VM activity: loading scene now, guest eye buffers next.
// Two eye viewports on one panel, matching hollywood's render model.
class VrLoadingActivity : Activity(), GLSurfaceView.Renderer {
    private var startMs = 0L
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startMs = System.currentTimeMillis()
        val view = GLSurfaceView(this)
        view.setEGLContextClientVersion(2)
        view.setRenderer(this)
        setContentView(view)
    }
    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 1f)
    }
    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {}
    override fun onDrawFrame(gl: GL10?) {
        val t = (System.currentTimeMillis() - startMs) / 1000f
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        val w = 0; val h = 0
        // scissor two eyes; draw a rotating dot ring in each via clear color pulse
        val pulse = 0.5f + 0.5f * sin(t * 3f)
        GLES20.glEnable(GLES20.GL_SCISSOR_TEST)
        val size = IntArray(4)
        GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, size, 0)
        val vw = size[2]; val vh = size[3]
        for (eye in 0..1) {
            GLES20.glScissor(eye * vw / 2, 0, vw / 2, vh)
            GLES20.glClearColor(0.05f, 0f, 0.12f * pulse, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            val cx = eye * vw / 2 + vw / 4
            val cy = vh / 2
            val r = vh / 8
            for (i in 0 until 12) {
                val a = t * 2f + i * 0.5236f
                val x = cx + (cos(a) * r).toInt()
                val y = cy + (sin(a) * r).toInt()
                GLES20.glScissor(x - 12, y - 12, 24, 24)
                GLES20.glClearColor(0.66f, 0f, 0.97f, 1f)
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            }
        }
        GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
    }
}
''')
print("prism patch part 18a (stereo VM activity) applied")
mf_path = pathlib.Path("app/src/main/AndroidManifest.xml")
if mf_path.is_file():
    t = mf_path.read_text()
    if "vr.headtracking" not in t:
        anchor = '            android:name=".ui.VrLoadingActivity"'
        assert t.count(anchor) == 1, "vr manifest anchor"
        t = t.replace(anchor, anchor + '\n            android:screenOrientation="landscape"')
        t = t.replace("<application", '    <uses-feature android:name="android.hardware.vr.headtracking" android:required="false" android:version="1" />\n    <application', 1)
        t = t.replace("</application>",
            '        <meta-data android:name="com.oculus.supportedDevices" android:value="quest|quest2|quest3|quest3s|questpro" />\n'
            '    </application>')
        mf_path.write_text(t)
        print("prism patch part 18b (manifest vr meta) applied")
