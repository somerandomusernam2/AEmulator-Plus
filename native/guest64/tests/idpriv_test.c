// Host test of idpriv.h (who may change ids, the SELinux context an app / core service shows):
//   python3 -m ziglang cc -Wall -Wextra -Werror -o idpriv_test tests/idpriv_test.c && ./idpriv_test
#include <stdio.h>
#include <string.h>
#include <stdlib.h>
typedef unsigned long long u64;
#define NR_getpid 172
#define S0(n) ((void)(n), 4242L)
int g_uid = 10592, g_gid = 10592;

static const char *g_mock_cmd_self = "";
static const char *g_mock_cmd_100 = "system_server";
static const char *g_mock_cmd_101 = "/system/bin/servicemanager";
static const char *g_mock_cmd_102 = "/vendor/bin/vndservicemanager";
static const char *g_mock_cmd_103 = "/system/bin/hwservicemanager";
static const char *g_mock_cmd_104 = "com.android.settings";
static int mock_read_cmdline(long pid, char *out, unsigned cap) {
    const char *s = 0;
    if (pid <= 0) s = g_mock_cmd_self;
    else if (pid == 100) s = g_mock_cmd_100;
    else if (pid == 101) s = g_mock_cmd_101;
    else if (pid == 102) s = g_mock_cmd_102;
    else if (pid == 103) s = g_mock_cmd_103;
    else if (pid == 104) s = g_mock_cmd_104;
    if (!s || !s[0] || cap < 2) return 0;
    size_t n = strlen(s);
    if (n >= cap) n = cap - 1;
    memcpy(out, s, n);
    out[n] = 0;
    return 1;
}
#define IDP_READ_CMDLINE mock_read_cmdline

#define IDP_HAVE_IDS 1
static int ids_read(long pid, u64 id[2]) {
    if (pid == 100 || pid == 104) { id[0] = 1000; id[1] = 1000; return 1; }
    if (pid == 101 || pid == 102 || pid == 103) { id[0] = 1000; id[1] = 1000; return 1; }
    if (pid == 200) { id[0] = 10592; id[1] = 10592; return 1; }
    return 0;
}

#include "../idpriv.h"

#define CHECK(c) do { if (!(c)) { printf("FAIL line %d: %s\n", __LINE__, #c); exit(1); } } while (0)

int main(void) {
    char b[96];
    // App contexts: NUL-terminated with NO trailing newline (length = strlen + 1, matching Linux / aemuseld)
    CHECK(idp_context(b, 10592, 0) == sizeof "u:r:untrusted_app:s0:c80,c258,c512,c768" && !strcmp(b, "u:r:untrusted_app:s0:c80,c258,c512,c768"));
    CHECK(idp_context(b, 10592, 1) == sizeof "u:r:app_zygote:s0:c512,c768" && !strcmp(b, "u:r:app_zygote:s0:c512,c768"));
    CHECK(idp_context(b, 90001, 0) == sizeof "u:r:isolated_app:s0:c512,c768" && !strcmp(b, "u:r:isolated_app:s0:c512,c768"));
    CHECK(idp_context(b, 1010100, 0) == sizeof "u:r:untrusted_app:s0:c100,c256,c522,c768" && !strcmp(b, "u:r:untrusted_app:s0:c100,c256,c522,c768"));
    CHECK(idp_context(b, 1000, 0) == 0 && idp_context(b, 0, 0) == 0);

    // Core system domains and fallback (no trailing '\n')
    CHECK(idp_domain_ctx(b, 1000, 1, 0, "system_server") == sizeof "u:r:system_server:s0" && !strcmp(b, "u:r:system_server:s0"));
    CHECK(idp_domain_ctx(b, 1000, 1, 0, "com.android.settings") == sizeof "u:r:su:s0" && !strcmp(b, "u:r:su:s0"));
    CHECK(idp_domain_ctx(b, 0, 1, 0, "system_server") == sizeof "u:r:su:s0" && !strcmp(b, "u:r:su:s0"));              // wrong uid for system_server
    CHECK(idp_domain_ctx(b, 10123, 1, 0, "system_server") == sizeof "u:r:untrusted_app:s0:c123,c256,c512,c768" && strstr(b, "untrusted_app"));       // app cannot spoof system_server
    CHECK(idp_domain_ctx(b, 1000, 1, 0, "/system/bin/servicemanager") == 22 && !strcmp(b, "u:r:servicemanager:s0"));
    CHECK(idp_domain_ctx(b, 0, 1, 0, "/system/bin/servicemanager") == 22 && !strcmp(b, "u:r:servicemanager:s0"));
    CHECK(idp_domain_ctx(b, 1000, 1, 0, "/vendor/bin/vndservicemanager") == 25 && !strcmp(b, "u:r:vndservicemanager:s0"));
    CHECK(idp_domain_ctx(b, 1000, 1, 0, "/system/bin/vndservicemanager") == 25 && !strcmp(b, "u:r:vndservicemanager:s0"));
    CHECK(idp_domain_ctx(b, 1000, 1, 0, "/system/bin/hwservicemanager") == 24 && !strcmp(b, "u:r:hwservicemanager:s0"));
    CHECK(idp_domain_ctx(b, 0, 0, 0, "system_server") == 21 && !strcmp(b, "u:r:system_server:s0"));   // uid unknown (API 21-28)
    CHECK(idp_domain_ctx(b, 0, 0, 0, "") == 10 && !strcmp(b, "u:r:su:s0"));

    // /proc/<pid>/attr/current through every spelling of the path (NUL-terminated, no '\n')
    g_uid = 10592; g_mock_cmd_self = "com.example.app";
    CHECK(idp_attr_line(b, "/proc/self/attr/current") == 40 && !strcmp(b, "u:r:untrusted_app:s0:c80,c258,c512,c768"));
    CHECK(idp_attr_line(b, "/proc/thread-self/attr/current") == 40 && !strcmp(b, "u:r:untrusted_app:s0:c80,c258,c512,c768"));
    CHECK(idp_attr_line(b, "/proc/4242/attr/current") == 40 && !strcmp(b, "u:r:untrusted_app:s0:c80,c258,c512,c768"));
    g_uid = 0; g_mock_cmd_self = "/system/bin/init";
    CHECK(idp_attr_line(b, "/proc/self/attr/current") == 10 && !strcmp(b, "u:r:su:s0"));
    CHECK(idp_attr_line(b, "/proc/1/attr/current") == 10 && !strcmp(b, "u:r:su:s0"));                 // another process, ids & cmdline unknown
    g_uid = 1000; g_mock_cmd_self = "/vendor/bin/vndservicemanager";
    CHECK(idp_attr_line(b, "/proc/self/attr/current") == 25 && !strcmp(b, "u:r:vndservicemanager:s0"));
    CHECK(idp_attr_line(b, "/proc/100/attr/current") == 21 && !strcmp(b, "u:r:system_server:s0"));
    CHECK(idp_attr_line(b, "/proc/101/attr/current") == 22 && !strcmp(b, "u:r:servicemanager:s0"));
    CHECK(idp_attr_line(b, "/proc/102/attr/current") == 25 && !strcmp(b, "u:r:vndservicemanager:s0"));
    CHECK(idp_attr_line(b, "/proc/103/attr/current") == 24 && !strcmp(b, "u:r:hwservicemanager:s0"));
    CHECK(idp_attr_line(b, "/proc/104/attr/current") == 10 && !strcmp(b, "u:r:su:s0"));
    CHECK(idp_attr_line(b, "/proc/200/attr/current") == 40 && !strcmp(b, "u:r:untrusted_app:s0:c80,c258,c512,c768"));

    // BR_TRANSACTION_SEC_CTX helper (idp_binder_ctx)
    CHECK(idp_binder_ctx(b, 100, 1000) == 21 && !strcmp(b, "u:r:system_server:s0"));
    CHECK(idp_binder_ctx(b, 101, 1000) == 22 && !strcmp(b, "u:r:servicemanager:s0"));
    CHECK(idp_binder_ctx(b, 102, 1000) == 25 && !strcmp(b, "u:r:vndservicemanager:s0"));
    CHECK(idp_binder_ctx(b, 104, 1000) == 10 && !strcmp(b, "u:r:su:s0"));
    CHECK(idp_binder_ctx(b, 200, 10592) == 40 && !strcmp(b, "u:r:untrusted_app:s0:c80,c258,c512,c768"));
    CHECK(idp_binder_ctx(b, 0, 1000) == 10 && !strcmp(b, "u:r:su:s0"));

    // a zygote child (still root): may set anything; then its capset() asks for no capabilities (a plain app)
    g_uid = 0;
    CHECK(idp_ok3(0, 0, 0, 10100, 10100, 10100));
    unsigned none[6] = { 0 };
    idp_capset(0, none);
    g_uid = 10100;
    CHECK(!idp_priv(10100));
    CHECK(!idp_ok3(10100, 10100, 10100, 10000, -1, -1));            // setresuid(10000): EPERM
    CHECK(!idp_ok3(10100, 10100, 10100, -1, 10000, -1));
    CHECK(!idp_ok3(10100, 10100, 10100, 0, 0, 0));
    CHECK(idp_ok3(10100, 10100, 10100, 10100, 10100, 10100));       // its own ids: fine
    CHECK(idp_ok3(10100, 10100, 10100, -1, -1, -1));
    // and it can never take the capability back
    unsigned want[6] = { 0xc0, 0xc0, 0xc0, 0, 0, 0 };               // CAP_SETUID | CAP_SETGID
    idp_capset(10100, want);
    CHECK(!idp_priv(10100));

    // an app zygote: root child -> setresuid(app) -> capset(SETUID|SETGID): may start its isolated children
    g_idp_perm = -1; g_idp_setid_cap = 0;
    CHECK(idp_ok3(0, 0, 0, 10200, 10200, 10200));
    idp_capset(0, want);
    CHECK(idp_priv(10200) && idp_ok3(10200, 10200, 10200, 90001, 90001, 90001));
    CHECK(idp_context(b, 10200, g_idp_setid_cap) && strstr(b, "app_zygote"));
    // system services (uid < 10000) are not restricted
    g_idp_perm = -1; g_idp_setid_cap = 0;
    CHECK(idp_ok3(1000, 1000, 1000, 1013, 1013, 1013));
    printf("idpriv ok\n");
    return 0;
}
