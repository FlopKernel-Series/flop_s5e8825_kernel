/* SPDX-License-Identifier: GPL-2.0 */
#ifndef _LINUX_KSU_HOOK_COMPAT_H
#define _LINUX_KSU_HOOK_COMPAT_H

#include <linux/jump_label.h>

#ifdef CONFIG_KSU_MANUAL_HOOK
#define KSU_MANUAL_HOOK_SITES 1
#endif

#endif /* _LINUX_KSU_HOOK_COMPAT_H */
