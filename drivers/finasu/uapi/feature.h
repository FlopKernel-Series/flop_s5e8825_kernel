/* SPDX-License-Identifier: GPL-2.0-only WITH Linux-syscall-note */
#ifndef __KSU_UAPI_FEATURE_H
#define __KSU_UAPI_FEATURE_H

enum ksu_feature_id {
    KSU_FEATURE_SU_COMPAT = 0,
    KSU_FEATURE_KERNEL_UMOUNT = 1,
    KSU_FEATURE_SULOG = 2,
    KSU_FEATURE_ADB_ROOT = 3,
    KSU_FEATURE_SELINUX_HIDE = 4,
    KSU_FEATURE_DYNAMIC_MANAGER = 5,
    KSU_FEATURE_AVC_SPOOF = 6,
    // Preserve FinaSU IDs 5/6 and their persisted configuration meanings.
    KSU_FEATURE_SHELL_SU_ADB_ONLY = 7,
    /* Additive: the kernel honours the authorized-appid list for dynamic managers. */
    KSU_FEATURE_DYNAMIC_MANAGER_GRANTS = 8,
    KSU_FEATURE_UTS_VIEW = 9,
    KSU_FEATURE_MOUNT_VIEW_FILTER = 10,

    KSU_FEATURE_MAX
};

#endif
