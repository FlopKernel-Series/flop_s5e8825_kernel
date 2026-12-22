#![allow(clippy::unreadable_literal)]
use anyhow::{Result, bail};

use crate::ksu_uapi;
use std::cell::Cell;
use std::fs;
use std::io;
use std::os::fd::RawFd;
use std::sync::OnceLock;

// sigsys handler
std::thread_local! {
    #[allow(clippy::missing_const_for_thread_local)]
    static SVC_IN_FLIGHT: Cell<bool> = const { Cell::new(false) };
    #[allow(clippy::missing_const_for_thread_local)]
    static SIGSYS_OCCURRED: Cell<bool> = const { Cell::new(false) };
}

const SYS_SECCOMP: libc::c_int = 1;

fn with_svc_call<F, R>(call: F) -> R
where
    F: FnOnce() -> R,
{
    SVC_IN_FLIGHT.with(|in_flight| in_flight.set(true));
    let result = call();
    SVC_IN_FLIGHT.with(|in_flight| in_flight.set(false));
    result
}

fn take_sigsys_occurred() -> bool {
    SIGSYS_OCCURRED.with(|occurred| occurred.replace(false))
}

extern "C" fn sigsys_handler(
    _sig: libc::c_int,
    info: *mut libc::siginfo_t,
    ctx: *mut libc::c_void,
) {
    unsafe {
        if info.is_null() || ctx.is_null() || (*info).si_code != SYS_SECCOMP {
            return;
        }
        if SVC_IN_FLIGHT.with(Cell::get) {
            SIGSYS_OCCURRED.with(|occurred| occurred.set(true));
        }

        #[cfg(not(target_arch = "riscv64"))]
        let ucontext = ctx.cast::<libc::ucontext_t>();
        #[cfg(target_arch = "aarch64")]
        {
            (*ucontext).uc_mcontext.regs[0] = (-libc::EPERM) as u64;
        }
        #[cfg(target_arch = "x86_64")]
        {
            let rax = libc::REG_RAX as usize;
            (*ucontext).uc_mcontext.gregs[rax] = i64::from(-libc::EPERM);
        }
        #[cfg(target_arch = "riscv64")]
        {
            let ucontext = ctx.cast::<ksu_uapi::ucontext_t>();
            (*ucontext).uc_mcontext.__gregs[ksu_uapi::REG_A0 as usize] =
                (-libc::EPERM) as libc::c_ulong;
        }
    }
}

pub fn setup_sigsys_handler() {
    unsafe {
        let mut sa: libc::sigaction = std::mem::zeroed();
        sa.sa_flags = libc::SA_SIGINFO;
        sa.sa_sigaction = sigsys_handler as *const () as usize;
        libc::sigemptyset(std::ptr::addr_of_mut!(sa.sa_mask));
        if libc::sigaction(libc::SIGSYS, std::ptr::addr_of!(sa), std::ptr::null_mut()) != 0 {
            let error = std::io::Error::last_os_error();
            log::warn!("Failed to set SIGSYS handler: {error}");
        }
    }
}

const DRIVER_FD_NAME: &str = "anon_inode:[ksu_driver]";
const SU_DRIVER_FD_NAME: &str = "anon_inode:[ksu_driver_su]";

// Global driver fd cache
static DRIVER_FD: OnceLock<RawFd> = OnceLock::new();
static INFO_CACHE: OnceLock<ksu_uapi::ksu_get_info_cmd> = OnceLock::new();

fn scan_driver_fd() -> io::Result<Option<RawFd>> {
    let fd_dir = fs::read_dir("/proc/self/fd")?;
    let mut driver_fd = None;

    for entry in fd_dir.flatten() {
        if let Ok(fd_num) = entry.file_name().to_string_lossy().parse::<i32>() {
            let link_path = format!("/proc/self/fd/{fd_num}");
            if let Ok(target) = fs::read_link(&link_path) {
                let target_str = target.to_string_lossy();
                if target_str == SU_DRIVER_FD_NAME {
                    return Ok(Some(fd_num));
                }
                if target_str == DRIVER_FD_NAME {
                    driver_fd = Some(fd_num);
                }
            }
        }
    }

    Ok(driver_fd)
}

pub fn claim_inherited_driver_fd() -> io::Result<()> {
    if DRIVER_FD.get().is_none()
        && let Some(fd) = scan_driver_fd()?
    {
        let _ = DRIVER_FD.set(fd);
    }
    Ok(())
}

// Get cached driver fd
fn init_driver_fd() -> Option<RawFd> {
    let fd = scan_driver_fd().ok().flatten();
    if fd.is_none() {
        let mut fd = -1;
        with_svc_call(|| unsafe {
            libc::syscall(
                libc::SYS_reboot,
                ksu_uapi::KSU_INSTALL_MAGIC1,
                ksu_uapi::KSU_INSTALL_MAGIC2,
                0,
                &mut fd,
            )
        });
        if take_sigsys_occurred() {
            eprintln!("KernelSU driver install syscall was blocked by seccomp");
            log::error!("KernelSU driver install syscall was blocked by seccomp");
        }
        if fd >= 0 { Some(fd) } else { None }
    } else {
        fd
    }
}

// ioctl wrapper using libc
fn ksuctl<T>(request: u32, arg: *mut T) -> Result<i32> {
    use std::io;

    let fd = *DRIVER_FD.get_or_init(|| init_driver_fd().unwrap_or(-1));
    if fd < 0 {
        bail!("could not retrieve kernelsu driver fd")
    }
    unsafe {
        let ret = libc::ioctl(fd as libc::c_int, request as i32, arg);
        if ret < 0 {
            return Err(anyhow::Error::new(io::Error::last_os_error()).context("ksuctl failed"));
        }
        Ok(ret)
    }
}

// API implementations
pub fn get_info() -> ksu_uapi::ksu_get_info_cmd {
    *INFO_CACHE.get_or_init(|| {
        let mut cmd = ksu_uapi::ksu_get_info_cmd {
            version: 0,
            flags: 0,
            features: 0,
            uapi_version: 0,
        };
        if ksuctl(ksu_uapi::KSU_IOCTL_GET_INFO, &raw mut cmd).is_err() {
            let _ = ksuctl(ksu_uapi::KSU_IOCTL_GET_INFO_LEGACY, &raw mut cmd);
        }
        cmd
    })
}

pub fn get_version() -> i32 {
    get_info().version as i32
}

pub fn get_full_version() -> Option<String> {
    let mut cmd = ksu_uapi::ksu_get_full_version_cmd {
        version_full: [0; 64],
    };
    if ksuctl(ksu_uapi::KSU_IOCTL_GET_FULL_VERSION, &raw mut cmd).is_err() {
        return None;
    }
    let bytes = cmd
        .version_full
        .iter()
        .map(|c| c.to_ne_bytes()[0])
        .collect::<Vec<_>>();
    let end = bytes.iter().position(|c| *c == 0).unwrap_or(bytes.len());
    let value = String::from_utf8_lossy(&bytes[..end]).into_owned();
    (!value.is_empty()).then_some(value)
}

pub fn is_late_load() -> bool {
    get_info().flags & ksu_uapi::KSU_GET_INFO_FLAG_LATE_LOAD != 0
}

pub fn is_lkm() -> bool {
    get_info().flags & ksu_uapi::KSU_GET_INFO_FLAG_LKM != 0
}

pub fn is_preinit_supported() -> bool {
    get_info().flags & ksu_uapi::KSU_GET_INFO_FLAG_PREINIT != 0
}

pub fn lookup_symbols(names: &[&str]) -> Result<Vec<Option<u64>>> {
    let mut result = Vec::with_capacity(names.len());
    for chunk in names.chunks(ksu_uapi::KSU_LOOKUP_SYMBOLS_MAX as usize) {
        let names = chunk
            .iter()
            .map(|name| std::ffi::CString::new(*name))
            .collect::<std::result::Result<Vec<_>, _>>()?;
        let pointers: Vec<u64> = names.iter().map(|name| name.as_ptr() as u64).collect();
        let mut addrs = vec![0u64; chunk.len()];
        let mut cmd = ksu_uapi::ksu_lookup_symbols_cmd {
            names: pointers.as_ptr() as u64,
            addrs: addrs.as_mut_ptr() as u64,
            count: chunk.len() as u32,
            flags: 0,
        };
        ksuctl(ksu_uapi::KSU_IOCTL_LOOKUP_SYMBOLS, &raw mut cmd)?;
        result.extend(addrs.into_iter().map(|addr| (addr != 0).then_some(addr)));
    }
    Ok(result)
}

pub const fn uapi_version() -> u32 {
    ksu_uapi::KERNEL_SU_UAPI_VERSION
}

pub fn runtime_mode() -> &'static str {
    if is_late_load() {
        "late-load"
    } else if is_lkm() {
        "lkm"
    } else {
        "built-in"
    }
}

pub fn ensure_uapi_version_matched() -> anyhow::Result<()> {
    let kernel_uapi = get_info().uapi_version;
    let userspace_uapi = uapi_version();
    if kernel_uapi != userspace_uapi {
        bail!(
            "UAPI version mismatch: kernel={kernel_uapi}, ksud={userspace_uapi}. Please update KernelSU!"
        );
    }
    Ok(())
}

pub fn grant_root() -> Result<()> {
    ksuctl(ksu_uapi::KSU_IOCTL_GRANT_ROOT, std::ptr::null_mut::<u8>())?;
    Ok(())
}

fn report_event(event: u32) {
    let mut cmd = ksu_uapi::ksu_report_event_cmd { event };
    let _ = ksuctl(ksu_uapi::KSU_IOCTL_REPORT_EVENT, &raw mut cmd);
}

pub fn report_post_fs_data() {
    report_event(ksu_uapi::EVENT_POST_FS_DATA);
}

pub fn report_services() -> Result<bool> {
    let mut cmd = ksu_uapi::ksu_report_event_cmd {
        event: ksu_uapi::EVENT_SERVICES,
    };
    Ok(ksuctl(ksu_uapi::KSU_IOCTL_REPORT_EVENT, &raw mut cmd)? == 1)
}

pub fn report_boot_complete() {
    report_event(ksu_uapi::EVENT_BOOT_COMPLETED);
}

pub fn report_module_mounted() {
    report_event(ksu_uapi::EVENT_MODULE_MOUNTED);
}

pub fn check_kernel_safemode() -> bool {
    let mut cmd = ksu_uapi::ksu_check_safemode_cmd { in_safe_mode: 0 };
    let _ = ksuctl(ksu_uapi::KSU_IOCTL_CHECK_SAFEMODE, &raw mut cmd);
    cmd.in_safe_mode != 0
}

pub fn check_kernel_fastbootd() -> bool {
    let mut cmd = ksu_uapi::ksu_check_fastbootd_cmd { requested: 0 };
    let _ = ksuctl(ksu_uapi::KSU_IOCTL_CHECK_FASTBOOTD, &raw mut cmd);
    cmd.requested != 0
}

pub fn set_sepolicy(payload: *const u8, payload_len: u64) -> Result<i32> {
    let mut ioctl_cmd = crate::ksu_uapi::ksu_set_sepolicy_cmd {
        data_len: payload_len,
        data: payload as u64,
    };

    ksuctl(ksu_uapi::KSU_IOCTL_SET_SEPOLICY, &raw mut ioctl_cmd)
}

#[derive(Debug, Clone, Copy, Default)]
pub struct FeatureState {
    pub value: u64,
    pub supported: bool,
    pub forced: bool,
}

/// Get feature value and boot-config flags from kernel.
pub fn get_feature(feature_id: u32) -> Result<FeatureState> {
    let mut cmd = ksu_uapi::ksu_get_feature_cmd {
        feature_id,
        value: 0,
        supported: 0,
    };
    ksuctl(ksu_uapi::KSU_IOCTL_GET_FEATURE, &raw mut cmd)?;
    let flags = u32::from(cmd.supported);
    Ok(FeatureState {
        value: cmd.value,
        supported: flags & ksu_uapi::KSU_FEATURE_FLAG_SUPPORTED != 0,
        forced: flags & ksu_uapi::KSU_FEATURE_FLAG_FORCED != 0,
    })
}

/// Set feature value in kernel
pub fn set_feature(feature_id: u32, value: u64) -> Result<()> {
    let mut cmd = ksu_uapi::ksu_set_feature_cmd { feature_id, value };
    ksuctl(ksu_uapi::KSU_IOCTL_SET_FEATURE, &raw mut cmd)?;
    Ok(())
}

pub fn get_uts_view_config() -> Result<ksu_uapi::ksu_uts_view_config> {
    let mut cmd = unsafe { std::mem::zeroed::<ksu_uapi::ksu_uts_view_config>() };
    ksuctl(ksu_uapi::KSU_IOCTL_GET_UTS_VIEW_CONFIG, &raw mut cmd)?;
    Ok(cmd)
}

pub fn set_uts_view_config(config: &ksu_uapi::ksu_uts_view_config) -> Result<()> {
    let mut cmd = *config;
    ksuctl(ksu_uapi::KSU_IOCTL_SET_UTS_VIEW_CONFIG, &raw mut cmd)?;
    Ok(())
}

pub fn get_netisolate_config() -> Result<ksu_uapi::ksu_netisolate_config> {
    let mut cmd = unsafe { std::mem::zeroed::<ksu_uapi::ksu_netisolate_config>() };
    ksuctl(ksu_uapi::KSU_IOCTL_GET_NETISOLATE_CONFIG, &raw mut cmd)?;
    Ok(cmd)
}

pub fn set_netisolate_config(config: &ksu_uapi::ksu_netisolate_config) -> Result<()> {
    let mut cmd = *config;
    ksuctl(ksu_uapi::KSU_IOCTL_SET_NETISOLATE_CONFIG, &raw mut cmd)?;
    Ok(())
}

pub fn get_netisolate_policies() -> Result<ksu_uapi::ksu_netisolate_policies> {
    let mut cmd = unsafe { std::mem::zeroed::<ksu_uapi::ksu_netisolate_policies>() };
    ksuctl(ksu_uapi::KSU_IOCTL_GET_NETISOLATE_POLICIES, &raw mut cmd)?;
    Ok(cmd)
}

pub fn set_netisolate_policies(config: &ksu_uapi::ksu_netisolate_policies) -> Result<()> {
    let mut cmd = *config;
    ksuctl(ksu_uapi::KSU_IOCTL_SET_NETISOLATE_POLICIES, &raw mut cmd)?;
    Ok(())
}

pub fn get_netisolate_events() -> Result<ksu_uapi::ksu_netisolate_events> {
    let mut events = unsafe { std::mem::zeroed::<ksu_uapi::ksu_netisolate_events>() };
    ksuctl(ksu_uapi::KSU_IOCTL_GET_NETISOLATE_EVENTS, &raw mut events)?;
    Ok(events)
}

pub fn clear_netisolate_events() -> Result<()> {
    let mut events = unsafe { std::mem::zeroed::<ksu_uapi::ksu_netisolate_events>() };
    ksuctl(ksu_uapi::KSU_IOCTL_CLEAR_NETISOLATE_EVENTS, &raw mut events)?;
    Ok(())
}

pub fn get_wrapped_fd(fd: RawFd) -> Result<RawFd> {
    let mut cmd = ksu_uapi::ksu_get_wrapper_fd_cmd {
        fd: fd as u32,
        flags: 0,
    };
    let result = ksuctl(ksu_uapi::KSU_IOCTL_GET_WRAPPER_FD, &raw mut cmd)?;
    Ok(result)
}

pub fn get_sulog_fd() -> Result<RawFd> {
    let mut cmd = ksu_uapi::ksu_get_sulog_fd_cmd { flags: 0 };
    let result = ksuctl(ksu_uapi::KSU_IOCTL_GET_SULOG_FD, &raw mut cmd)?;
    Ok(result)
}

#[allow(dead_code)]
pub fn get_uid_policy_snapshot(
    cmd: &mut ksu_uapi::ksu_get_uid_policy_snapshot_cmd,
    entries: &mut [ksu_uapi::ksu_uid_policy],
) -> Result<()> {
    cmd.entries = entries.as_mut_ptr() as u64;
    cmd.capacity = u32::try_from(entries.len())?;
    cmd.reserved = [0; 3];
    ksuctl(ksu_uapi::KSU_IOCTL_GET_UID_POLICY_SNAPSHOT, cmd)?;
    Ok(())
}

#[allow(dead_code)]
pub fn get_uid_policy_event_fd(generation: u64) -> Result<RawFd> {
    let mut cmd = ksu_uapi::ksu_get_uid_policy_event_fd_cmd {
        generation,
        flags: 0,
        reserved: 0,
    };
    ksuctl(ksu_uapi::KSU_IOCTL_GET_UID_POLICY_EVENT_FD, &raw mut cmd)
}

/// Get mark status for a process (pid=0 returns total marked count)
pub fn mark_get(pid: i32) -> Result<u32> {
    let mut cmd = ksu_uapi::ksu_manage_mark_cmd {
        operation: ksu_uapi::KSU_MARK_GET,
        pid,
        result: 0,
    };
    ksuctl(ksu_uapi::KSU_IOCTL_MANAGE_MARK, &raw mut cmd)?;
    Ok(cmd.result)
}

/// Mark a process (pid=0 marks all processes)
pub fn mark_set(pid: i32) -> Result<()> {
    let mut cmd = ksu_uapi::ksu_manage_mark_cmd {
        operation: ksu_uapi::KSU_MARK_MARK,
        pid,
        result: 0,
    };
    ksuctl(ksu_uapi::KSU_IOCTL_MANAGE_MARK, &raw mut cmd)?;
    Ok(())
}

/// Unmark a process (pid=0 unmarks all processes)
pub fn mark_unset(pid: i32) -> Result<()> {
    let mut cmd = ksu_uapi::ksu_manage_mark_cmd {
        operation: ksu_uapi::KSU_MARK_UNMARK,
        pid,
        result: 0,
    };
    ksuctl(ksu_uapi::KSU_IOCTL_MANAGE_MARK, &raw mut cmd)?;
    Ok(())
}

/// Refresh mark for all running processes
pub fn mark_refresh() -> Result<()> {
    let mut cmd = ksu_uapi::ksu_manage_mark_cmd {
        operation: ksu_uapi::KSU_MARK_REFRESH,
        pid: 0,
        result: 0,
    };
    ksuctl(ksu_uapi::KSU_IOCTL_MANAGE_MARK, &raw mut cmd)?;
    Ok(())
}

pub fn nuke_ext4_sysfs(mnt: &str) -> anyhow::Result<()> {
    let c_mnt = std::ffi::CString::new(mnt)?;
    let mut ioctl_cmd = ksu_uapi::ksu_nuke_ext4_sysfs_cmd {
        arg: c_mnt.as_ptr() as u64,
    };
    ksuctl(ksu_uapi::KSU_IOCTL_NUKE_EXT4_SYSFS, &raw mut ioctl_cmd)?;
    Ok(())
}

/// Wipe all entries from umount list
pub fn umount_list_wipe() -> Result<()> {
    let mut cmd = ksu_uapi::ksu_add_try_umount_cmd {
        arg: 0,
        flags: 0,
        mode: ksu_uapi::KSU_UMOUNT_WIPE,
    };
    ksuctl(ksu_uapi::KSU_IOCTL_ADD_TRY_UMOUNT, &raw mut cmd)?;
    Ok(())
}

/// Add mount point to umount list
pub fn umount_list_add(path: &str, flags: u32) -> anyhow::Result<()> {
    let c_path = std::ffi::CString::new(path)?;
    let mut cmd = ksu_uapi::ksu_add_try_umount_cmd {
        arg: c_path.as_ptr() as u64,
        flags,
        mode: ksu_uapi::KSU_UMOUNT_ADD,
    };
    ksuctl(ksu_uapi::KSU_IOCTL_ADD_TRY_UMOUNT, &raw mut cmd)?;
    Ok(())
}

/// Delete mount point from umount list
pub fn umount_list_del(path: &str) -> anyhow::Result<()> {
    let c_path = std::ffi::CString::new(path)?;
    let mut cmd = ksu_uapi::ksu_add_try_umount_cmd {
        arg: c_path.as_ptr() as u64,
        flags: 0,
        mode: ksu_uapi::KSU_UMOUNT_DEL,
    };
    ksuctl(ksu_uapi::KSU_IOCTL_ADD_TRY_UMOUNT, &raw mut cmd)?;
    Ok(())
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct UmountEntry {
    pub path: String,
    pub flags: u32,
}

pub fn is_errno(error: &anyhow::Error, errno: i32) -> bool {
    error.chain().any(|source| {
        source
            .downcast_ref::<io::Error>()
            .is_some_and(|error| error.raw_os_error() == Some(errno))
    })
}

/// Read a consistent snapshot of the kernel umount list.
pub fn umount_list() -> Result<Vec<UmountEntry>> {
    let entry_size = std::mem::size_of::<ksu_uapi::ksu_try_umount_entry>();
    let mut capacity = 16usize;

    loop {
        let mut entries: Vec<ksu_uapi::ksu_try_umount_entry> =
            vec![unsafe { std::mem::zeroed() }; capacity];
        let mut cmd = ksu_uapi::ksu_get_try_umount_cmd {
            size: (capacity * entry_size) as u32,
            count: 0,
            entries: entries.as_mut_ptr() as u64,
        };

        match ksuctl(ksu_uapi::KSU_IOCTL_GET_TRY_UMOUNT, &raw mut cmd) {
            Ok(_) => {
                let count = cmd.count as usize;
                if count > entries.len() {
                    bail!(
                        "kernel returned {count} umount entries into {}",
                        entries.len()
                    );
                }
                let mut result = Vec::with_capacity(count);
                for entry in entries.into_iter().take(count) {
                    let bytes = entry
                        .path
                        .iter()
                        .map(|&byte| byte.to_ne_bytes()[0])
                        .collect::<Vec<_>>();
                    let len = bytes
                        .iter()
                        .position(|&byte| byte == 0)
                        .unwrap_or(bytes.len());
                    if len == bytes.len() {
                        bail!("kernel returned an unterminated umount path");
                    }
                    result.push(UmountEntry {
                        path: String::from_utf8(bytes[..len].to_vec()).map_err(|_| {
                            anyhow::anyhow!("kernel returned a non-UTF-8 umount path")
                        })?,
                        flags: entry.flags,
                    });
                }
                return Ok(result);
            }
            Err(error) if is_errno(&error, libc::ENOSPC) => {
                let required = cmd.size as usize;
                let next = required
                    .div_ceil(entry_size)
                    .max(capacity.saturating_mul(2))
                    .min(ksu_uapi::KSU_TRY_UMOUNT_MAX_ENTRIES as usize);
                if next <= capacity {
                    return Err(error.context("kernel umount list keeps changing while reading"));
                }
                capacity = next;
            }
            Err(error) if is_errno(&error, libc::ENOTTY) => {
                return Err(error.context("this kernel does not support listing the umount list"));
            }
            Err(error) => return Err(error),
        }
    }
}

/// Set current process's process group to init_group (pgid = 0)
pub fn set_init_pgrp() -> Result<()> {
    ksuctl(
        ksu_uapi::KSU_IOCTL_SET_INIT_PGRP,
        std::ptr::null_mut::<u8>(),
    )?;
    Ok(())
}

pub fn set_ksu_no_new_privs() -> anyhow::Result<()> {
    let result = ksuctl(
        ksu_uapi::KSU_IOCTL_DISABLE_ESCAPE_TO_ROOT,
        std::ptr::null_mut::<u8>(),
    )?;
    if result != 0 {
        bail!("unexpected result: {result}");
    }
    Ok(())
}

pub fn dynamic_manager_compat(cmd: &mut ksu_uapi::ksu_dynamic_manager_compat_cmd) -> Result<()> {
    ksuctl(ksu_uapi::KSU_IOCTL_DYNAMIC_MANAGER_COMPAT, cmd)?;
    Ok(())
}

/// Atomically replace the kernel's dynamic-manager signature table.
///
/// An empty slice clears the table.
pub fn set_dynamic_managers(signs: &[ksu_uapi::ksu_dynamic_manager_sign]) -> Result<()> {
    let mut cmd = ksu_uapi::ksu_dynamic_manager_cmd {
        count: signs.len() as u32,
        signs: signs.as_ptr() as u64,
    };
    ksuctl(ksu_uapi::KSU_IOCTL_SET_DYNAMIC_MANAGERS, &raw mut cmd)?;
    Ok(())
}

/// Atomically replace the kernel's authorized dynamic-manager appid list.
///
/// An empty slice authorizes nobody. The first successful call also switches the
/// kernel from the legacy rule (any trusted signature is a manager) to the
/// strict one, and both the list and that switch are persisted by the kernel.
pub fn set_dynamic_manager_grants(appids: &[u32]) -> Result<()> {
    let mut cmd = ksu_uapi::ksu_dynamic_manager_grants_cmd {
        count: appids.len() as u32,
        reserved: 0,
        appids: appids.as_ptr() as u64,
    };
    ksuctl(ksu_uapi::KSU_IOCTL_SET_DYNAMIC_MANAGER_GRANTS, &raw mut cmd)?;
    Ok(())
}

/// Query the kernel's tracked dynamic-manager candidates.
///
/// Mirrors the `KSU_IOCTL_GET_DYNAMIC_MANAGERS` query used by the manager UI;
/// kept here so the userspace wrapper stays complete alongside the setter.
pub fn get_dynamic_managers() -> Result<Vec<ksu_uapi::ksu_dynamic_manager_app>> {
    let capacity = ksu_uapi::KSU_DYNAMIC_MANAGER_MAX_APPS as usize;
    let mut apps = vec![ksu_uapi::ksu_dynamic_manager_app { appid: 0, flags: 0 }; capacity];
    let mut cmd = ksu_uapi::ksu_get_dynamic_managers_cmd {
        count: capacity as u32,
        total_count: 0,
        apps: apps.as_mut_ptr() as u64,
    };
    ksuctl(ksu_uapi::KSU_IOCTL_GET_DYNAMIC_MANAGERS, &raw mut cmd)?;
    let written = (cmd.count as usize).min(apps.len());
    if cmd.total_count as usize > written {
        log::warn!(
            "dynamic manager: kernel tracks {} app(s), only {written} returned",
            cmd.total_count
        );
    }
    apps.truncate(written);
    Ok(apps)
}
