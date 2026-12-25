// Host test of iptables_stub.h: python -m ziglang cc -Wall -Wextra -o /tmp/iptables_stub_test native/guest64/tests/iptables_stub_test.c && /tmp/iptables_stub_test
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

typedef unsigned long long u64;

static u64 slen(const char *s) { return (u64)strlen(s); }
static int pre(const char *s, const char *p) { return strncmp(s, p, strlen(p)) == 0; }

// In-memory stdin/stdout test harness with configurable chunking and EINTR injection.
static const char *g_in_buf;
static u64 g_in_len, g_in_pos, g_in_max_chunk;
static int g_in_eintr_every, g_in_calls;

static char g_out_buf[8192];
static u64 g_out_len, g_out_max_chunk;
static int g_out_eintr_every, g_out_calls;

static long test_read(int fd, void *buf, u64 len) {
    (void)fd;
    g_in_calls++;
    if (g_in_eintr_every > 0 && (g_in_calls % g_in_eintr_every) == 0) return -4;
    if (g_in_pos >= g_in_len) return 0;
    u64 avail = g_in_len - g_in_pos;
    u64 n = len < avail ? len : avail;
    if (g_in_max_chunk > 0 && n > g_in_max_chunk) n = g_in_max_chunk;
    memcpy(buf, g_in_buf + g_in_pos, (size_t)n);
    g_in_pos += n;
    return (long)n;
}

static long test_write(int fd, const void *buf, u64 len) {
    (void)fd;
    g_out_calls++;
    if (g_out_eintr_every > 0 && (g_out_calls % g_out_eintr_every) == 0) return -4;
    u64 n = len;
    if (g_out_max_chunk > 0 && n > g_out_max_chunk) n = g_out_max_chunk;
    if (g_out_len + n >= sizeof g_out_buf) {
        fprintf(stderr, "output buffer overflow\n");
        exit(1);
    }
    memcpy(g_out_buf + g_out_len, buf, (size_t)n);
    g_out_len += n;
    g_out_buf[g_out_len] = 0;
    return (long)n;
}

#define IPT_READ(fd, buf, len) test_read((fd), (buf), (len))
#define IPT_WRITE(fd, buf, len) test_write((fd), (buf), (len))
#include "../iptables_stub.h"

#define CHECK(c) do { if (!(c)) { fprintf(stderr, "FAIL line %d: %s\n", __LINE__, #c); exit(1); } } while (0)

static void reset_io(const char *input, u64 in_chunk, int in_eintr, u64 out_chunk, int out_eintr) {
    g_in_buf = input;
    g_in_len = input ? (u64)strlen(input) : 0;
    g_in_pos = 0;
    g_in_max_chunk = in_chunk;
    g_in_eintr_every = in_eintr;
    g_in_calls = 0;
    g_out_len = 0;
    g_out_buf[0] = 0;
    g_out_max_chunk = out_chunk;
    g_out_eintr_every = out_eintr;
    g_out_calls = 0;
}

// Mirrors AOSP system/netd/server/TetherController.cpp addForwardChainStats() after drainAndWaitForAck() strips "#PING\n".
static int aosp_parse_tether_stats(const char *raw_with_ping) {
    const char *ping = strstr(raw_with_ping, "#PING\n");
    if (!ping || ping[6] != '\0') return -121;
    size_t body_len = (size_t)(ping - raw_with_ping);
    char body[2048];
    if (body_len >= sizeof body) return -121;
    memcpy(body, raw_with_ping, body_len);
    body[body_len] = '\0';

    const char *p = body;
    // Two non-empty header lines required by TetherController::addForwardChainStats().
    for (int hdr = 0; hdr < 2; hdr++) {
        if (*p == '\0') return -121;
        const char *nl = strchr(p, '\n');
        size_t l = nl ? (size_t)(nl - p) : strlen(p);
        if (l == 0) return -121;
        p = nl ? (nl + 1) : (p + l);
    }
    // Any remaining line (including a trailing blank line!) fails sscanf and returns -EREMOTEIO (-121).
    if (*p != '\0') return -121;
    return 0;
}

int main(void) {
    // 1. Standard AOSP netd GET_TETHER_STATS_COMMAND (IPv4 and IPv6).
    const char *get_stats =
        "*filter\n"
        "-nvx -L tetherctrl_counters\n"
        "COMMIT\n"
        "#PING\n";

    reset_io(get_stats, 0, 0, 0, 0);
    ipt_restore_loop(0);
    CHECK(strcmp(g_out_buf,
        "Chain tetherctrl_counters (0 references)\n"
        "    pkts      bytes target     prot opt in     out     source               destination\n"
        "#PING\n") == 0);
    CHECK(aosp_parse_tether_stats(g_out_buf) == 0);

    reset_io(get_stats, 0, 0, 0, 0);
    ipt_restore_loop(1);
    CHECK(strcmp(g_out_buf,
        "Chain tetherctrl_counters (0 references)\n"
        "    pkts      bytes target     prot in     out     source               destination\n"
        "#PING\n") == 0);
    CHECK(aosp_parse_tether_stats(g_out_buf) == 0);

    // 2. 1-byte reads, partial 3-byte writes, and EINTR on both read and write.
    reset_io(get_stats, 1, 5, 3, 7);
    ipt_restore_loop(0);
    CHECK(aosp_parse_tether_stats(g_out_buf) == 0);

    // 3. Variant -L / --list forms and CRLF line endings.
    char chain[64];
    CHECK(ipt_find_list_chain("-nvx -L tetherctrl_counters", chain, sizeof chain) && strcmp(chain, "tetherctrl_counters") == 0);
    CHECK(ipt_find_list_chain("-L tetherctrl_counters -nvx", chain, sizeof chain) && strcmp(chain, "tetherctrl_counters") == 0);
    CHECK(ipt_find_list_chain("-nvxL tetherctrl_counters", chain, sizeof chain) && strcmp(chain, "tetherctrl_counters") == 0);
    CHECK(ipt_find_list_chain("--list tetherctrl_counters", chain, sizeof chain) && strcmp(chain, "tetherctrl_counters") == 0);
    CHECK(ipt_find_list_chain("--list=tetherctrl_counters", chain, sizeof chain) && strcmp(chain, "tetherctrl_counters") == 0);
    CHECK(ipt_find_list_chain("-t filter -w 5 -nvx -L bw_global_alert -Z", chain, sizeof chain) && strcmp(chain, "bw_global_alert") == 0);
    CHECK(ipt_find_list_chain("-L", chain, sizeof chain) && strcmp(chain, "INPUT") == 0);
    CHECK(ipt_find_list_chain("-nvx -L -Z", chain, sizeof chain) && strcmp(chain, "INPUT") == 0);
    CHECK(ipt_find_list_chain("--list=", chain, sizeof chain) && strcmp(chain, "INPUT") == 0);

    // 4. Non-list commands and tricky comments/rules must NOT emit anything.
    CHECK(!ipt_find_list_chain("", chain, sizeof chain));
    CHECK(!ipt_find_list_chain("*filter", chain, sizeof chain));
    CHECK(!ipt_find_list_chain(":tetherctrl_counters - [0:0]", chain, sizeof chain));
    CHECK(!ipt_find_list_chain("COMMIT", chain, sizeof chain));
    CHECK(!ipt_find_list_chain("# -L tetherctrl_counters", chain, sizeof chain));
    CHECK(!ipt_find_list_chain("-A INPUT -m comment --comment \"-L fake\" -j ACCEPT", chain, sizeof chain));
    CHECK(!ipt_find_list_chain("-A INPUT -m comment --comment -L -j ACCEPT", chain, sizeof chain));
    CHECK(!ipt_find_list_chain("-N tetherctrl_counters", chain, sizeof chain));
    CHECK(!ipt_find_list_chain("-F tetherctrl_counters", chain, sizeof chain));
    CHECK(!ipt_find_list_chain("-X tetherctrl_counters", chain, sizeof chain));
    CHECK(!ipt_find_list_chain("-S tetherctrl_counters", chain, sizeof chain));

    // 5. Multiple batches in one persistent stream: rule batch (no output except #PING) followed by list batch.
    const char *multi =
        "*filter\r\n"
        "-N tetherctrl_counters\r\n"
        "-A tetherctrl_FORWARD -j tetherctrl_counters\r\n"
        "COMMIT\r\n"
        "#PING\r\n"
        "*filter\n"
        "-nvx -L tetherctrl_counters\n"
        "COMMIT\n"
        "#PING\n";
    reset_io(multi, 7, 0, 0, 0);
    ipt_restore_loop(0);
    CHECK(strcmp(g_out_buf,
        "#PING\n"
        "Chain tetherctrl_counters (0 references)\n"
        "    pkts      bytes target     prot opt in     out     source               destination\n"
        "#PING\n") == 0);

    // 6. Overlong line (> 1024 bytes) containing "-L fake" past the buffer limit must not trigger a false list.
    char overlong[2048];
    memset(overlong, 'a', 1200);
    memcpy(overlong, "-A INPUT ", 9);
    memcpy(overlong + 1200, " -L fake\n#PING\n", 16);
    reset_io(overlong, 0, 0, 0, 0);
    ipt_restore_loop(0);
    CHECK(strcmp(g_out_buf, "#PING\n") == 0);

    // 7. Standalone iptables / ip6tables argv handling.
    char *argv_list[] = { "iptables", "-t", "filter", "-nvx", "-L", "tetherctrl_counters", NULL };
    reset_io(NULL, 0, 0, 0, 0);
    CHECK(ipt_argv_list(6, argv_list, 0) == 1);
    CHECK(strcmp(g_out_buf,
        "Chain tetherctrl_counters (0 references)\n"
        "    pkts      bytes target     prot opt in     out     source               destination\n") == 0);

    char *argv_add[] = { "ip6tables", "-A", "INPUT", "-j", "ACCEPT", NULL };
    reset_io(NULL, 0, 0, 0, 0);
    CHECK(ipt_argv_list(5, argv_add, 1) == 0);
    CHECK(g_out_len == 0);

    printf("iptables_stub ok\n");
    return 0;
}
