// iptables_stub.h - stand-in for iptables-restore / ip6tables-restore / iptables / ip6tables (Added for AEmulator Plus, 2026-12-24)
//
// Included by native/guest64/{26..37}/run64.c after S3, NR_read, NR_write, slen, pre, memcpy.
//
// netd keeps persistent iptables-restore and ip6tables-restore processes and synchronizes each batch with a "#PING"
// line that the tool echoes back (IptablesRestoreController). Rule modifications are accepted silently, while list
// commands (-L / --list, such as TetherController's "-nvx -L tetherctrl_counters") must output the standard two-line
// empty chain header before "#PING" (and NO trailing blank line); otherwise TetherController::addForwardChainStats()
// returns -EREMOTEIO (121), which crashes system_server during NetworkStatsService boot phase 550 on Android 13+.

#ifndef AEMU_IPTABLES_STUB_H
#define AEMU_IPTABLES_STUB_H

#ifndef IPT_READ
#define IPT_READ(fd, buf, len) S3(NR_read, (fd), (buf), (len))
#endif
#ifndef IPT_WRITE
#define IPT_WRITE(fd, buf, len) S3(NR_write, (fd), (buf), (len))
#endif

static void ipt_write_all(const char *buf, u64 len) {
    u64 off = 0;
    while (off < len) {
        long r = IPT_WRITE(1, buf + off, len - off);
        if (r == -4 /* EINTR */) continue;
        if (r <= 0) return;
        off += (u64)r;
    }
}

static int ipt_is_space(char c) {
    return c == ' ' || c == '\t' || c == '\r';
}

static int ipt_tok_eq(const char *tok, u64 tlen, const char *lit) {
    u64 n = slen(lit);
    if (tlen != n) return 0;
    for (u64 i = 0; i < n; i++) if (tok[i] != lit[i]) return 0;
    return 1;
}

static int ipt_tok_pre(const char *tok, u64 tlen, const char *lit) {
    u64 n = slen(lit);
    if (tlen < n) return 0;
    for (u64 i = 0; i < n; i++) if (tok[i] != lit[i]) return 0;
    return 1;
}

// Commands mutually exclusive with -L (so a rule line like "-A ... --comment -L" can never be mistaken for a list).
static int ipt_is_other_cmd(const char *tok, u64 tlen) {
    if (tlen == 2 && tok[0] == '-') {
        char c = tok[1];
        return c == 'A' || c == 'I' || c == 'D' || c == 'R' || c == 'N' ||
               c == 'X' || c == 'F' || c == 'P' || c == 'E' || c == 'C' || c == 'S';
    }
    return ipt_tok_eq(tok, tlen, "--append") || ipt_tok_eq(tok, tlen, "--insert") ||
           ipt_tok_eq(tok, tlen, "--delete") || ipt_tok_eq(tok, tlen, "--replace") ||
           ipt_tok_eq(tok, tlen, "--new-chain") || ipt_tok_eq(tok, tlen, "--delete-chain") ||
           ipt_tok_eq(tok, tlen, "--flush") || ipt_tok_eq(tok, tlen, "--policy") ||
           ipt_tok_eq(tok, tlen, "--rename-chain") || ipt_tok_eq(tok, tlen, "--check") ||
           ipt_tok_eq(tok, tlen, "--list-rules");
}

// Options that always consume the following token as a value.
static int ipt_takes_value(const char *tok, u64 tlen) {
    if (tlen == 2 && tok[0] == '-') {
        char c = tok[1];
        return c == 't' || c == 'j' || c == 'g' || c == 'm' ||
               c == 'i' || c == 'o' || c == 's' || c == 'd' || c == 'p';
    }
    return ipt_tok_eq(tok, tlen, "--table") || ipt_tok_eq(tok, tlen, "--jump") ||
           ipt_tok_eq(tok, tlen, "--goto") || ipt_tok_eq(tok, tlen, "--match") ||
           ipt_tok_eq(tok, tlen, "--in-interface") || ipt_tok_eq(tok, tlen, "--out-interface") ||
           ipt_tok_eq(tok, tlen, "--source") || ipt_tok_eq(tok, tlen, "--destination") ||
           ipt_tok_eq(tok, tlen, "--protocol") || ipt_tok_eq(tok, tlen, "--comment") ||
           ipt_tok_eq(tok, tlen, "--log-prefix");
}

// Recognizes -L, --list, --list=<chain>, and bundled short flags ending in L (e.g. -nvxL).
static int ipt_is_list_flag(const char *tok, u64 tlen, const char **eq_chain, u64 *eq_len) {
    *eq_chain = 0;
    *eq_len = 0;
    if (ipt_tok_eq(tok, tlen, "-L") || ipt_tok_eq(tok, tlen, "--list")) return 1;
    if (ipt_tok_pre(tok, tlen, "--list=")) {
        *eq_chain = tok + 7;
        *eq_len = tlen - 7;
        return 1;
    }
    if (tlen >= 2 && tok[0] == '-' && tok[1] != '-' && tok[tlen - 1] == 'L') {
        for (u64 i = 1; i + 1 < tlen; i++) {
            char c = tok[i];
            if (c != 'n' && c != 'v' && c != 'x' && c != '4' && c != '6' && c != 'w' && c != 'Z') return 0;
        }
        return 1;
    }
    return 0;
}

static void ipt_copy_chain(char *dst, u64 cap, const char *src, u64 n) {
    if (cap == 0) return;
    u64 o = 0;
    for (u64 i = 0; i < n && o + 1 < cap; i++) {
        unsigned char c = (unsigned char)src[i];
        if (c >= 0x21 && c <= 0x7e) dst[o++] = (char)c;
    }
    if (o == 0) {
        const char *def = "INPUT";
        while (*def && o + 1 < cap) dst[o++] = *def++;
    }
    dst[o] = 0;
}

static void ipt_emit_list_header(const char *chain, int is_v6) {
    static const char h4[] = "    pkts      bytes target     prot opt in     out     source               destination\n";
    static const char h6[] = "    pkts      bytes target     prot in     out     source               destination\n";
    static const char pfx[] = "Chain ";
    static const char sfx[] = " (0 references)\n";
    char out[256];
    u64 clen = slen(chain);
    if (clen == 0) { chain = "INPUT"; clen = 5; }
    if (clen > 63) clen = 63;
    u64 o = 0;
    memcpy(out + o, pfx, sizeof pfx - 1); o += sizeof pfx - 1;
    memcpy(out + o, chain, clen);         o += clen;
    memcpy(out + o, sfx, sizeof sfx - 1); o += sizeof sfx - 1;
    const char *h = is_v6 ? h6 : h4;
    u64 hlen = is_v6 ? (sizeof h6 - 1) : (sizeof h4 - 1);
    memcpy(out + o, h, hlen);             o += hlen;
    ipt_write_all(out, o);
}

// Parse one iptables-restore command line. If it is a list command (-L / --list), writes the chain name
// (default "INPUT") to chain_out and returns 1; otherwise returns 0.
static int ipt_find_list_chain(const char *line, char *chain_out, u64 cap) {
    const char *p = line;
    while (ipt_is_space(*p)) p++;
    if (!*p || *p == '#' || *p == '*' || *p == ':') return 0;

    int skip_next = 0;
    while (*p) {
        while (ipt_is_space(*p)) p++;
        if (!*p) break;

        if (*p == '"') {
            p++;
            while (*p && *p != '"') {
                if (*p == '\\' && p[1]) p += 2;
                else p++;
            }
            if (*p == '"') p++;
            skip_next = 0;
            continue;
        }

        const char *tok = p;
        while (*p && !ipt_is_space(*p)) p++;
        u64 tlen = (u64)(p - tok);

        if (skip_next) { skip_next = 0; continue; }
        if (ipt_is_other_cmd(tok, tlen)) return 0;

        const char *eq_chain = 0;
        u64 eq_len = 0;
        if (ipt_is_list_flag(tok, tlen, &eq_chain, &eq_len)) {
            if (eq_chain) {
                ipt_copy_chain(chain_out, cap, eq_chain, eq_len);
                return 1;
            }
            while (ipt_is_space(*p)) p++;
            if (*p && *p != '-' && *p != '"') {
                const char *ctok = p;
                while (*p && !ipt_is_space(*p)) p++;
                ipt_copy_chain(chain_out, cap, ctok, (u64)(p - ctok));
            } else {
                ipt_copy_chain(chain_out, cap, 0, 0);
            }
            return 1;
        }

        if (ipt_takes_value(tok, tlen)) skip_next = 1;
    }
    return 0;
}

// Standalone iptables / ip6tables invocation: emit empty chain header if invoked with -L / --list.
static int ipt_argv_list(long argc, char **argv, int is_v6) {
    int skip_next = 0;
    for (long i = 1; i < argc && argv[i]; i++) {
        const char *tok = argv[i];
        u64 tlen = slen(tok);
        if (skip_next) { skip_next = 0; continue; }
        if (ipt_is_other_cmd(tok, tlen)) return 0;

        const char *eq_chain = 0;
        u64 eq_len = 0;
        if (ipt_is_list_flag(tok, tlen, &eq_chain, &eq_len)) {
            char chain[64];
            if (eq_chain) {
                ipt_copy_chain(chain, sizeof chain, eq_chain, eq_len);
            } else if (i + 1 < argc && argv[i + 1] && argv[i + 1][0] && argv[i + 1][0] != '-') {
                ipt_copy_chain(chain, sizeof chain, argv[i + 1], slen(argv[i + 1]));
            } else {
                ipt_copy_chain(chain, sizeof chain, 0, 0);
            }
            ipt_emit_list_header(chain, is_v6);
            return 1;
        }

        if (ipt_takes_value(tok, tlen)) skip_next = 1;
    }
    return 0;
}

// Persistent iptables-restore / ip6tables-restore loop: echoes #PING lines and answers -L list requests.
static void ipt_restore_loop(int is_v6) {
    char in[512], line[1024], chain[64];
    u64 len = 0;
    int over = 0;
    for (;;) {
        long n = IPT_READ(0, in, sizeof in);
        if (n == -4 /* EINTR */) continue;
        if (n <= 0) break;
        for (long i = 0; i < n; i++) {
            char c = in[i];
            if (c == '\n') {
                if (!over) {
                    if (len > 0 && line[len - 1] == '\r') len--;
                    line[len] = 0;
                    if (len >= 5 && pre(line, "#PING")) {
                        ipt_write_all("#PING\n", 6);
                    } else if (ipt_find_list_chain(line, chain, sizeof chain)) {
                        ipt_emit_list_header(chain, is_v6);
                    }
                }
                len = 0;
                over = 0;
            } else if (!over) {
                if (len + 1 < sizeof line) line[len++] = c;
                else over = 1;
            }
        }
    }
}

#endif
