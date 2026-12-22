#!/usr/bin/env python3
import os
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]

STUBS = r'''
#include <assert.h>
#include <errno.h>
#include <stdbool.h>
#include <stdio.h>
#include <string.h>
#include <sys/types.h>
#include "uapi/supercall.h"

typedef unsigned char u8;
typedef unsigned int u32;
typedef unsigned long long u64;
#define CONFIG_KSU_DYNAMIC_MANAGER 1
#define KSU_PER_USER_RANGE 100000
#define KERNEL_SU_VERSION 42
#define KSU_VERSION_FULL "stock"
#define KSU_FEATURE_MAX 17
#define __user
#define mutex_lock(x)
#define mutex_unlock(x)
#define strscpy(d,s,n) snprintf(d,n,"%s",s)
#define copy_to_user(d,s,n) (memcpy(d,s,n),0)
#define pr_err(...)
#define ksu_late_loaded 0
#define ksu_hook_backend_ready 1
#define ksu_preinit_enabled_param() 0
#define ksu_get_manager_appid() 10009
#define is_manager() 1
struct hlist_node { int n; };
static struct {uid_t val;} caller;
#define current_uid() caller
static u64 revision;
static bool memchr_inv(const u8 *p, int v, size_t n) {
    while (n--) if (*p++ != v) return true;
    return false;
}
_Static_assert(sizeof(struct ksu_get_info_cmd) == 16, "info");
_Static_assert(sizeof(struct ksu_get_info_legacy_cmd) == 12, "legacy");
_Static_assert(sizeof(struct ksu_get_full_version_cmd) == 64, "full");
_Static_assert(sizeof(struct ksu_dynamic_manager_app) == 8, "app stride");
_Static_assert(sizeof(struct ksu_dynamic_manager_compat_cmd) == 416, "compat");
'''

APPS = r'''
static struct dynamic_manager_app apps[] = {
    {.appid=10001, .trusted=true, .granted=true, .hash="same", .package="a"},
    {.appid=10002, .trusted=true, .granted=true, .hash="same", .package="b"},
};
static struct dynamic_manager_app *find_app_locked(uid_t id) {
    return id == 10001 ? apps : id == 10002 ? apps + 1 : NULL;
}
static bool ksu_is_dynamic_manager_uid(uid_t uid) {
    return find_app_locked(uid % 100000) != NULL;
}
'''

CHECK = r'''
static void check(uid_t id, u32 version, u32 api, const char *full) {
    caller.val = id;
    struct ksu_get_info_cmd a;
    struct ksu_get_info_legacy_cmd b;
    char c[256];
    assert(!do_get_info(&a) && !do_get_info_legacy(&b));
    assert(a.version == version && b.version == version && a.uapi_version == api);
    assert(a.features == 17 && a.flags == b.flags && a.features == b.features);
    memset(c, 1, sizeof(c));
    assert(!do_get_full_version(c) && !strcmp(c, full) && c[64] == 1);
    memset(c, 1, sizeof(c));
    assert(!do_get_full_version_compat(c) && !strcmp(c, full) && !c[254] && c[255] == 1);
}
int main(void) {
    assert(KSU_IOCTL_GET_INFO == 0x80104b02 && KSU_IOCTL_GET_INFO_LEGACY == 0x80004b02);
    assert(KSU_IOCTL_GET_FULL_VERSION == 0x80404b1d && KSU_IOCTL_GET_FULL_VERSION_COMPAT == 0x80004b64);
    assert(KSU_IOCTL_DYNAMIC_MANAGER_COMPAT == 0xc1a04b25);
    struct ksu_dynamic_manager_compat_cmd a = {.appid=10001}, b = {.appid=10002};
    check(10001, 42, 7, "stock");
    assert(!ksu_dynamic_manager_compat(&a) && !ksu_dynamic_manager_compat(&b));
    a.write = b.write = 1;
    a.compat.apk_version = 101;
    b.compat.apk_version = 202;
    assert(!ksu_dynamic_manager_compat(&a) && !ksu_dynamic_manager_compat(&b));
    a.compat.uapi_version = 6;
    assert(!ksu_dynamic_manager_compat(&a));
    check(10001, 101, 6, "stock");
    check(10002, 202, 7, "stock");
    b.compat.version = 0xffffffff;
    strcpy(b.compat.version_full, "B");
    assert(!ksu_dynamic_manager_compat(&b));
    check(110001, 101, 6, "stock");
    check(10002, 0xffffffff, 7, "B");
    apps[0].granted = false;
    reset_compat(apps);
    assert(ksu_dynamic_manager_compat(&a) == -ENOENT);
    apps[0].granted = true;
    assert(ksu_dynamic_manager_compat(&a) == -ESTALE);
    check(10001, 42, 7, "stock");
    check(10002, 0xffffffff, 7, "B");
    check(0, 42, 7, "stock");
    check(10009, 42, 7, "stock");
    assert(!valid_version_string("a\0b", 4) && !valid_version_string("\xc0\x80", 3));
    assert(!valid_version_string("\xed\xa0\x80", 4) && !valid_version_string("a\nb", 4));
    memset(b.compat.version_full, 'x', 64);
    assert(ksu_dynamic_manager_compat(&b) == -EINVAL);
    b.compat.version_full[63] = 0;
    assert(!ksu_dynamic_manager_compat(&b));
}
'''


class DynamicCompatTest(unittest.TestCase):
    def test_query_contract(self):
        src = (ROOT / 'kernel/manager/dynamic_manager.c').read_text()
        dispatch = (ROOT / 'kernel/supercall/dispatch.c').read_text()
        code = ''.join((
            STUBS, src[src.index('struct dynamic_manager_app {'):src.index('/* Fixed on-disk')],
            APPS, src[src.index('static void reset_compat'):src.index('void ksu_dynamic_manager_prune')],
            src[src.index('static bool valid_version_string'):src.index('static void do_persist_dynamic_manager')],
            dispatch[dispatch.index('static int do_get_info('):dispatch.index('static int do_report_event(')],
            CHECK,
        ))
        with tempfile.TemporaryDirectory() as tmp:
            binary = Path(tmp) / 'compat'
            subprocess.run([os.environ.get('CC', 'cc'), '-I', ROOT, '-x', 'c', '-', '-o', binary],
                           input=code, text=True, check=True)
            subprocess.run([binary], check=True)


if __name__ == '__main__':
    unittest.main()
