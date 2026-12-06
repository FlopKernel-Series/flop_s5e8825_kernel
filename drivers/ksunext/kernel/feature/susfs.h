#ifndef __KSU_H_SUSFS
#define __KSU_H_SUSFS

#include <linux/compiler_types.h>
#include <linux/errno.h>
#include <linux/types.h>

#ifdef CONFIG_KSU_SUSFS
void ksu_susfs_init(void);
void ksu_susfs_on_boot_completed(void);
int ksu_susfs_handle_cmd(unsigned int cmd, void __user **arg);
void ksu_susfs_flag_zygote_child(uid_t new_uid, bool zygote_next);
#else
static inline void ksu_susfs_init(void)
{
}
static inline void ksu_susfs_on_boot_completed(void)
{
}
static inline int ksu_susfs_handle_cmd(unsigned int cmd, void __user **arg)
{
	return -EINVAL;
}
static inline void ksu_susfs_flag_zygote_child(uid_t new_uid, bool zygote_next)
{
}
#endif

#endif
