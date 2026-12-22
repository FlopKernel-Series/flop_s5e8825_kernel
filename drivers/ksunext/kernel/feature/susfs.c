#include <linux/cred.h>
#include <linux/errno.h>
#include <linux/fs.h>
#include <linux/printk.h>
#include <linux/sched.h>
#include <linux/susfs.h>
#include <linux/susfs_def.h>
#include <linux/types.h>
#include <linux/workqueue.h>

#include "feature/susfs.h"
#include "manager/manager_identity.h"
#include "policy/allowlist.h"
#include "preinit/preinit.h"
#include "selinux/selinux.h"

extern struct work_struct susfs_extra_works;

void ksu_susfs_init(void)
{
	pr_info("susfs: init\n");
	susfs_init();
}

void ksu_susfs_on_boot_completed(void)
{
	susfs_start_sdcard_monitor_fn();
}

static void ksu_susfs_mark_umounted(bool zygote_next)
{
	susfs_set_current_proc_no_su();
	susfs_set_current_proc_umounted();
	if (zygote_next)
		susfs_set_current_proc_umounted_for_zygote_next();

	if (!work_pending(&susfs_extra_works))
		schedule_work(&susfs_extra_works);
}

void ksu_susfs_flag_zygote_child(uid_t new_uid, bool zygote_next)
{
	if (unlikely(is_uid_manager(new_uid)))
		return;

	if (is_isolated_process(new_uid) ||
	    ((is_appuid(new_uid) || new_uid == WEBVIEW_ZYGOTE_UID) &&
	     ksu_uid_should_umount(new_uid))) {
		ksu_susfs_mark_umounted(zygote_next);
		return;
	}

	if (!ksu_is_allow_uid_for_current(new_uid))
		susfs_set_current_proc_no_su();
}

int ksu_susfs_handle_cmd(unsigned int cmd, void __user **arg)
{
	switch (cmd) {
#ifdef CONFIG_KSU_SUSFS_SUS_PATH
	case CMD_SUSFS_ADD_SUS_PATH:
		susfs_add_sus_path(arg);
		break;
	case CMD_SUSFS_ADD_SUS_PATH_LOOP:
		susfs_add_sus_path_loop(arg);
		break;
	case CMD_SUSFS_SET_SUS_PATH_UID_FILTER:
		susfs_set_sus_path_uid_filter(arg);
		break;
#endif
#ifdef CONFIG_KSU_SUSFS_SUS_MOUNT
	case CMD_SUSFS_HIDE_SUS_MNTS_FOR_NON_SU_PROCS:
		susfs_set_hide_sus_mnts_for_non_su_procs(arg);
		break;
#endif
#ifdef CONFIG_KSU_SUSFS_SUS_KSTAT
	case CMD_SUSFS_ADD_SUS_KSTAT:
	case CMD_SUSFS_ADD_SUS_KSTAT_STATICALLY:
		susfs_add_sus_kstat(arg);
		break;
	case CMD_SUSFS_UPDATE_SUS_KSTAT:
		susfs_update_sus_kstat(arg);
		break;
#endif
#ifdef CONFIG_KSU_SUSFS_SPOOF_UNAME
	case CMD_SUSFS_SET_UNAME:
		susfs_set_uname(arg);
		break;
#endif
#ifdef CONFIG_KSU_SUSFS_ENABLE_LOG
	case CMD_SUSFS_ENABLE_LOG:
		susfs_enable_log(arg);
		break;
#endif
#ifdef CONFIG_KSU_SUSFS_SPOOF_CMDLINE_OR_BOOTCONFIG
	case CMD_SUSFS_SET_CMDLINE_OR_BOOTCONFIG:
		susfs_set_cmdline_or_bootconfig(arg);
		break;
#endif
#ifdef CONFIG_KSU_SUSFS_OPEN_REDIRECT
	case CMD_SUSFS_ADD_OPEN_REDIRECT:
		susfs_add_open_redirect(arg);
		break;
#endif
#ifdef CONFIG_KSU_SUSFS_SUS_MAP
	case CMD_SUSFS_ADD_SUS_MAP:
		susfs_add_sus_map(arg);
		break;
#endif
#ifdef CONFIG_KSU_SUSFS_PRIORITY_UID_FILTER
	case CMD_SUSFS_SET_PRIORITY_UID_FILTER:
		susfs_set_priority_uid_filter(arg);
		break;
#endif
	case CMD_SUSFS_ENABLE_AVC_LOG_SPOOFING:
		susfs_set_avc_log_spoofing(arg);
		break;
	case CMD_SUSFS_SHOW_ENABLED_FEATURES:
		susfs_get_enabled_features(arg);
		break;
	case CMD_SUSFS_SHOW_VARIANT:
		susfs_show_variant(arg);
		break;
	case CMD_SUSFS_SHOW_VERSION:
		susfs_show_version(arg);
		break;
	default:
		return -EINVAL;
	}

	return 0;
}

#ifdef KSU_NO_PREINIT
int ksu_setup_preinit_file(struct filename **filename_ptr, struct user_arg_ptr *argv_user)
{
	return 0;
}

int ksu_preinit_handle_post_execveat(int *fd, struct filename **filename_ptr, void *argv_user,
				     void *envp_user, int *flags, int *retval, int *preinit_fd)
{
	return 0;
}
#endif
