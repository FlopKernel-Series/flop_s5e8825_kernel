use anyhow::{Context, Ok, Result, bail};
use clap::Parser;
use std::path::PathBuf;

use android_logger::Config;
use log::{LevelFilter, error, info};

use crate::boot_patch::{BootPatchArgs, BootRestoreArgs};
use crate::lkm_image::BootPatchV2Args;
use crate::module::regenerate_preinit;
use crate::{
    apk_sign, assets, debug, defs, init_event, ksu_uapi, ksucalls, module, module_config, sulog,
    umount_config, utils,
};

/// KernelSU userspace cli
#[derive(Parser, Debug)]
#[command(author, version = defs::FULL_VERSION, about, long_about = None)]
struct Args {
    #[command(subcommand)]
    command: Commands,
}

#[derive(clap::Subcommand, Debug)]
enum Commands {
    /// Manage the built-in FolkZygisk provider
    Zygisk {
        #[command(subcommand)]
        command: crate::zygisk::Command,
    },
    /// Manage the built-in Sui extension
    Sui {
        #[command(subcommand)]
        command: crate::sui::Command,
    },
    /// Hide the bootloader unlock state from system properties
    BootHide {
        #[command(subcommand)]
        command: crate::boot_hide::Command,
    },
    /// Flash an AnyKernel3 ZIP (requires root)
    Anykernel3 {
        zip: PathBuf,
        #[arg(long)]
        inactive_slot: bool,
    },
    /// Manage existing SUSFS implementations (does not load modules)
    Susfs {
        #[command(subcommand)]
        command: crate::susfs::Command,
    },
    /// Manage the built-in UTS view (uname spoof)
    UtsView {
        #[command(subcommand)]
        command: crate::uts_view::Command,
    },
    /// Manage kernel UID network isolation
    Netisolate {
        #[command(subcommand)]
        command: crate::netisolate::Command,
    },
    /// Manage KernelSU modules
    Module {
        #[command(subcommand)]
        command: Module,
    },
    /// Manage plugins
    Plugin {
        #[command(subcommand)]
        command: crate::plugin::Command,
    },
    /// Manage installed Linux kernel modules
    Kmod {
        #[command(subcommand)]
        command: crate::kernel_module::Command,
    },

    /// Trigger `post-fs-data` event
    PostFsData,

    /// Trigger `service` event
    Services,

    /// Run sulog reader daemon. Not for user. Use `ksud debug sulogd` to launch daemon.
    #[command(hide = true)]
    Sulogd,

    /// Trigger `boot-complete` event
    BootCompleted,

    /// Probes the plugin Lua engine.
    #[command(hide = true)]
    LuaProbe,

    /// Load kernelsu.ko and execute late-load stage scripts
    LateLoad {
        /// Use adb root to execute late-load for jailbreaking by Magica
        #[arg(long, default_missing_value = "5555", num_args = 0..=1)]
        magica: Option<u16>,

        /// Pass allow_shell=1 when loading kernelsu.ko
        #[arg(long)]
        allow_shell: bool,

        /// Restore adb properties after magica late-load
        #[arg(long)]
        post_magica: bool,

        /// Specify kernel KMI version instead of auto-detection
        #[arg(long)]
        kmi: Option<String>,

        /// manager package name
        #[arg(long, default_value_t = String::from(defs::DEFAULT_PACKAGE_NAME))]
        package_name: String,
    },

    /// Emulate system reboot
    SoftReboot,

    /// Load a kernel module with kallsyms access
    Insmod {
        /// kernel module path
        module: PathBuf,
        /// module load parameters (e.g. key=val key2=val2)
        #[arg(trailing_var_arg = true, allow_hyphen_values = true, num_args = 0..)]
        params: Vec<String>,
    },

    /// Install KernelSU userspace component to system
    Install {
        #[arg(long, default_value = None)]
        libadbroot: Option<PathBuf>,

        #[arg(long, default_value = None)]
        data_path: Option<PathBuf>,
    },

    /// Unload KernelSU kernel module (LKM Only)
    Unload,

    /// Uninstall KernelSU modules and itself(LKM Only)
    Uninstall {
        #[arg(long, default_value_t = String::from(defs::DEFAULT_PACKAGE_NAME))]
        package_name: String,
    },

    /// SELinux policy Patch tool
    Sepolicy {
        #[command(subcommand)]
        command: Sepolicy,
    },

    /// Manage App Profiles
    Profile {
        #[command(subcommand)]
        command: Profile,
    },

    /// Manage kernel features
    Feature {
        #[command(subcommand)]
        command: Feature,
    },

    /// Patch boot or init_boot images to apply KernelSU
    BootPatch(BootPatchArgs),

    /// Restore boot or init_boot images patched by KernelSU
    BootRestore(BootRestoreArgs),

    /// Patch KernelSU into a boot image
    ///
    /// Always operates on a boot image; never selects init_boot or vendor_boot.
    BootPatchV2(BootPatchV2Args),

    /// Show boot information
    BootInfo {
        #[command(subcommand)]
        command: BootInfo,
    },
    /// For developers
    Debug {
        #[command(subcommand)]
        command: Debug,
    },
    /// Kernel interface
    Kernel {
        #[command(subcommand)]
        command: Kernel,
    },

    /// Manage persisted custom umount mount points
    UmountConfig {
        #[command(subcommand)]
        command: UmountConfig,
    },

    /// Resetprop - Magisk-compatible system property tool
    #[command(disable_help_flag = true)]
    Resetprop {
        /// Arguments passed to resetprop
        #[arg(trailing_var_arg = true, allow_hyphen_values = true, num_args = 0..)]
        args: Vec<String>,
    },

    /// Manage initrc injection
    Initrc {
        #[command(subcommand)]
        command: Initrc,
    },

    /// Manage built-in module mounting (Folk Mount)
    Mount {
        #[command(subcommand)]
        command: Mount,
    },

    /// Manage the built-in NoMount backend
    Nomount {
        #[command(subcommand)]
        command: Nomount,
    },

    /// Manage dynamic managers
    Dynamic {
        #[command(subcommand)]
        command: Dynamic,
    },
}

#[derive(clap::Subcommand, Debug)]
enum BootInfo {
    /// show current kmi version
    CurrentKmi,

    /// show supported kmi versions
    SupportedKmis,

    /// check if device is A/B capable
    IsAbDevice,

    /// show auto-selected boot partition name
    DefaultPartition,

    /// list available partitions for current or OTA toggled slot
    AvailablePartitions,

    /// Read-only kernel values from the running and inactive boot slots
    KernelFacts,

    /// show slot suffix for current or OTA toggled slot
    SlotSuffix {
        /// toggle to another slot
        #[arg(short = 'u', long, default_value = "false")]
        ota: bool,
    },
}

#[derive(clap::Subcommand, Debug)]
enum Debug {
    /// Set the manager app, kernel CONFIG_KSU_DEBUG should be enabled.
    SetManager {
        /// manager package name
        #[arg(default_value_t = String::from(defs::DEFAULT_PACKAGE_NAME))]
        apk: String,
    },

    /// Get apk size and hash
    GetSign {
        /// apk path
        apk: String,
    },

    /// Root Shell
    Su {
        /// switch to gloabl mount namespace
        #[arg(short, long, default_value = "false")]
        global_mnt: bool,
    },

    /// Get kernel version
    Version,

    /// For testing
    Test,

    /// Extract an embedded binary to a specified path
    ExtractBinary {
        /// binary name (e.g. busybox, resetprop, bootctl)
        name: String,
        /// destination file path
        path: PathBuf,
    },

    /// Process mark management
    Mark {
        #[command(subcommand)]
        command: MarkCommand,
    },

    /// Launch sulogd daemon manually
    Sulogd,

    /// Get kernel info
    Info,

    /// Print default package name
    Package,
}

#[derive(clap::Subcommand, Debug)]
enum MarkCommand {
    /// Get mark status for a process (or all)
    Get {
        /// target pid (0 for total count)
        #[arg(default_value = "0")]
        pid: i32,
    },

    /// Mark a process
    Mark {
        /// target pid (0 for all processes)
        #[arg(default_value = "0")]
        pid: i32,
    },

    /// Unmark a process
    Unmark {
        /// target pid (0 for all processes)
        #[arg(default_value = "0")]
        pid: i32,
    },

    /// Refresh mark for all running processes
    Refresh,
}

#[derive(clap::Subcommand, Debug)]
enum Sepolicy {
    /// Patch sepolicy
    Patch {
        /// sepolicy statements
        sepolicy: String,
    },

    /// Apply sepolicy from file
    Apply {
        /// sepolicy file path
        file: String,
    },

    /// Check if sepolicy statement is supported/valid
    Check {
        /// sepolicy statements
        sepolicy: String,
    },
}

#[derive(clap::Subcommand, Debug)]
enum Module {
    /// Install module <ZIP>
    Install {
        /// module zip file path
        zip: String,
    },

    /// Undo module uninstall mark <id>
    UndoUninstall {
        /// module id
        id: String,
    },

    /// Uninstall module <id>
    Uninstall {
        /// module id
        id: String,
    },

    /// enable module <id>
    Enable {
        /// module id
        id: String,
    },

    /// disable module <id>
    Disable {
        // module id
        id: String,
    },

    /// keep a module enabled but stop injecting its files
    Skip {
        /// module id
        id: String,
        /// remove the skip mark instead of setting it
        #[arg(long)]
        off: bool,
    },

    /// run action for module <id>
    Action {
        // module id
        id: String,
    },

    /// list all modules
    List,

    Preinit {
        #[command(subcommand)]
        command: PreinitCmd,
    },

    /// manage module configuration
    Config {
        /// target internal module name (resolved as internal.<name>)
        #[arg(long)]
        internal: Option<String>,
        #[command(subcommand)]
        command: ModuleConfigCmd,
    },
}

#[derive(clap::Subcommand, Debug)]
enum PreinitCmd {
    Status,
    Reset,
}

#[derive(clap::Subcommand, Debug)]
enum ModuleConfigCmd {
    /// Get a config value
    Get {
        /// config key
        key: String,
    },

    /// Set a config value
    Set {
        /// config key
        key: String,
        /// config value (omit to read from stdin)
        value: Option<String>,
        /// read value from stdin (default if value not provided)
        #[arg(long)]
        stdin: bool,
        /// use temporary config (cleared on reboot)
        #[arg(short, long)]
        temp: bool,
    },

    /// List all config entries
    List,

    /// Delete a config entry
    Delete {
        /// config key
        key: String,
        /// delete from temporary config
        #[arg(short, long)]
        temp: bool,
    },

    /// Clear all config entries
    Clear {
        /// clear temporary config
        #[arg(short, long)]
        temp: bool,
    },
}

#[derive(clap::Subcommand, Debug)]
enum Profile {
    /// get root profile's selinux policy of <package-name>
    GetSepolicy {
        /// package name
        package: String,
    },

    /// set root profile's selinux policy of <package-name> to <profile>
    SetSepolicy {
        /// package name
        package: String,
        /// policy statements
        policy: String,
    },

    /// get template of <id>
    GetTemplate {
        /// template id
        id: String,
    },

    /// set template of <id> to <template string>
    SetTemplate {
        /// template id
        id: String,
        /// template string
        template: String,
    },

    /// delete template of <id>
    DeleteTemplate {
        /// template id
        id: String,
    },

    /// list all templates
    ListTemplates,
}

#[derive(clap::Subcommand, Debug)]
enum Feature {
    /// Get feature value and support status
    Get {
        /// Feature ID or name (su_compat, kernel_umount, sulog, adb_root, selinux_hide)
        id: String,
        /// Read from config file
        #[arg(long, default_value_t = false)]
        config: bool,
    },

    /// Set feature value
    Set {
        /// Feature ID or name
        id: String,
        /// Feature value (0=disable, 1=enable)
        value: u64,
    },

    /// List all available features
    List,

    /// Check feature status (supported/unsupported/managed/forced)
    Check {
        /// Feature ID or name (su_compat, kernel_umount, sulog, adb_root, selinux_hide)
        id: String,
    },

    /// Show shared feature values changed outside FinaSU since boot
    Changes,

    /// Load configuration from file and apply to kernel
    Load,

    /// Save current kernel feature states to file
    Save,
}

#[derive(clap::Subcommand, Debug)]
enum Kernel {
    /// Nuke ext4 sysfs
    NukeExt4Sysfs {
        /// mount point
        mnt: String,
    },
    /// Manage umount list
    Umount {
        #[command(subcommand)]
        command: UmountOp,
    },
    /// Notify that module is mounted
    NotifyModuleMounted,
}

#[derive(clap::Subcommand, Debug)]
enum UmountOp {
    /// List mount points currently registered in the kernel
    List {
        /// Emit JSON instead of a table
        #[arg(long)]
        json: bool,
    },
    /// Add mount point to umount list
    Add {
        /// mount point path
        mnt: String,
        /// umount flags (default: 0, MNT_DETACH: 2)
        #[arg(short, long, default_value = "0")]
        flags: u32,
    },
    /// Delete mount point from umount list
    Del {
        /// mount point path
        mnt: String,
    },
    /// Wipe all entries from umount list
    Wipe,
}

#[derive(clap::Subcommand, Debug)]
enum UmountConfig {
    /// List persisted custom mount points
    List,
    /// Persist a custom mount point and apply it to the running kernel
    Add {
        path: String,
        /// umount flags (default: 2, MNT_DETACH)
        #[arg(long, default_value_t = umount_config::MNT_DETACH)]
        flags: u32,
    },
    /// Remove a custom mount point without touching module registrations
    Del { path: String },
    /// Remove every custom mount point
    Clear,
    /// Apply persisted custom mount points to the running kernel
    Apply,
}

#[derive(clap::Subcommand, Debug)]
enum Initrc {
    /// Regenerate preinit rc file
    Refresh,
}

#[derive(clap::Subcommand, Debug)]
enum Mount {
    /// Print current provider, mode, and metamodule presence
    Status {
        /// Emit a single JSON object instead of key=value lines
        #[arg(long)]
        json: bool,
    },

    /// Set mount mode: auto | builtin | metamodule | nomount | off
    SetMode {
        /// one of: auto, builtin, metamodule, nomount, off
        mode: String,
    },

    /// Arm or disarm the capture of a boot that never finishes (on|off|dump)
    Capture {
        /// one of: on, off, dump
        action: String,
        /// seconds to wait before dumping, for `on`
        #[arg(default_value_t = 150)]
        seconds: u64,
    },
}

#[derive(clap::Subcommand, Debug)]
enum Nomount {
    /// Print driver state, rule counts, and UID exclusions
    Status {
        /// Emit a single JSON object instead of key=value lines
        #[arg(long)]
        json: bool,
    },

    /// Build the rule list from the modules without touching the kernel
    Inject {
        /// Report what would be applied; never talks to the kernel
        #[arg(long)]
        dry_run: bool,
        /// Emit a single JSON object instead of key=value lines
        #[arg(long)]
        json: bool,
        /// With --dry-run, print every rule and every skip reason
        #[arg(long)]
        verbose: bool,
    },

    /// Show the rules the kernel currently holds
    List {
        /// Emit a single JSON object instead of text
        #[arg(long)]
        json: bool,
    },

    /// Drop every redirection rule; UID exclusions are kept
    Clear,

    /// Add one module's rules to the running kernel without a reboot
    HotLoad {
        /// module id
        id: String,
    },

    /// Remove one module's rules from the running kernel without a reboot
    HotUnload {
        /// module id
        id: String,
    },

    /// Manage the UID exclusions (apps that see the stock filesystem)
    Uid {
        #[command(subcommand)]
        command: NomountUid,
    },
}

#[derive(clap::Subcommand, Debug)]
enum NomountUid {
    /// Show the active and stored UID exclusions
    List {
        /// Emit a single JSON object instead of text
        #[arg(long)]
        json: bool,
    },

    /// Replace the stored list with these UIDs, then apply it
    Set {
        /// UIDs to keep; omit to clear the list
        uids: Vec<u32>,
    },

    /// Add these UIDs to the stored list, then apply it
    Add {
        #[arg(required = true)]
        uids: Vec<u32>,
    },

    /// Remove these UIDs from the stored list, then apply it
    Del {
        #[arg(required = true)]
        uids: Vec<u32>,
    },

    /// Whether isolated processes also see the stock filesystem
    Isolated {
        /// `on` or `off`
        state: String,
    },
}

#[derive(clap::Subcommand, Debug)]
enum Dynamic {
    /// Read or replace the version overrides for an authorized app
    Compat { uid: u32, update: Option<String> },

    /// Print an APK's v2 signature without applying it
    GetSign {
        /// APK file path
        apk: Option<String>,
        /// UID of an installed package to resolve the APK from
        #[arg(long, value_name = "UID", conflicts_with = "apk")]
        uid: Option<u32>,
        /// Emit a single JSON object instead of text
        #[arg(long)]
        json: bool,
    },

    /// Persist and apply a size/hash signature
    SetHash {
        /// certificate length (decimal or 0x-prefixed hex)
        size: String,
        /// 64-character hex SHA-256 of the certificate
        hash: String,
    },

    /// Extract an APK's v2 signature, persist and apply it
    SetApk {
        /// APK file path
        apk: String,
        /// Manager APK versionCode to report to the kernel
        #[arg(long, value_name = "CODE")]
        version_code: Option<u32>,
    },

    /// Extract the signature of an installed UID's APK, persist and apply it
    SetUid {
        /// target UID
        uid: u32,
    },

    /// Authorize an already registered appid as a dynamic manager
    Grant {
        /// target UID
        uid: u32,
    },

    /// Revoke an authorized appid (its signature stays registered)
    Ungrant {
        /// target UID
        uid: u32,
    },

    /// List persisted dynamic manager signatures
    List {
        /// Emit the whole configuration as JSON
        #[arg(long)]
        json: bool,
    },

    /// Delete a persisted size/hash signature and apply
    Del {
        /// certificate length (decimal or 0x-prefixed hex)
        size: String,
        /// 64-character hex SHA-256 of the certificate
        hash: String,
    },

    /// Clear persisted signatures and apply an empty list
    Clear,
}

pub fn run() -> Result<()> {
    android_logger::init_once(
        Config::default()
            .with_max_level(crate::debug_select!(LevelFilter::Trace, LevelFilter::Info))
            .with_tag("KernelSU"),
    );

    ksucalls::setup_sigsys_handler();

    // the kernel executes su with argv[0] = "su" and replace it with us
    let arg0 = std::env::args().next().unwrap_or_default();
    if arg0 == "su" || arg0.ends_with("/su") {
        return crate::su::root_shell();
    }

    if arg0.ends_with("resetprop") {
        let all_args: Vec<String> = std::env::args().collect();
        crate::resetprop::resetprop_main(&all_args)
    }

    let cli = Args::parse();

    log::info!("command: {:?}", cli.command);

    let result = match cli.command {
        Commands::Anykernel3 { zip, inactive_slot } => {
            crate::anykernel3::flash(&zip, inactive_slot)
        }
        Commands::Susfs { command } => crate::susfs::run(command),
        Commands::UtsView { command } => crate::uts_view::run(&command),
        Commands::Netisolate { command } => crate::netisolate::run(&command),
        Commands::Zygisk { command } => crate::zygisk::run(&command),
        Commands::Sui { command } => crate::sui::run(&command),
        Commands::BootHide { command } => crate::boot_hide::run(&command),
        Commands::PostFsData => init_event::on_post_fs_data(),
        Commands::BootCompleted => {
            init_event::on_boot_completed();
            Ok(())
        }

        Commands::SoftReboot => crate::soft_reboot::soft_reboot(),

        Commands::Insmod { module, params } => debug::insmod(&module, &params),

        Commands::Plugin { command } => {
            utils::switch_mnt_ns(1)?;
            crate::plugin::run(command)
        }
        Commands::Kmod { command } => crate::kernel_module::run(command),

        Commands::Module { command } => {
            utils::switch_mnt_ns(1)?;
            match command {
                Module::Install { zip } => module::install_module(&zip),
                Module::UndoUninstall { id } => module::undo_uninstall_module(&id),
                Module::Uninstall { id } => module::uninstall_module(&id),
                Module::Enable { id } => module::enable_module(&id),
                Module::Disable { id } => module::disable_module(&id),
                Module::Skip { id, off } => module::set_skip_mount(&id, !off),
                Module::Action { id } => module::run_action(&id),
                Module::List => module::list_modules(),
                Module::Preinit { command } => match command {
                    PreinitCmd::Status => {
                        crate::preinit::print_status();
                        Ok(())
                    }
                    PreinitCmd::Reset => crate::preinit::reset_bootcount(),
                },
                Module::Config { internal, command } => {
                    let module_id = match internal {
                        Some(internal_name) => format!("internal.{internal_name}"),
                        None => std::env::var("KSU_MODULE").map_err(|_| {
                            anyhow::anyhow!(
                                "This command must be run in the context of a module or passed --internal <name>"
                            )
                        })?,
                    };
                    crate::module::validate_module_id(&module_id)?;

                    match command {
                        ModuleConfigCmd::Get { key } => {
                            // Use merge_configs to respect priority (temp overrides persist)
                            let config = module_config::merge_configs(&module_id)?;
                            match config.get(&key) {
                                Some(value) => {
                                    println!("{value}");
                                    Ok(())
                                }
                                None => anyhow::bail!("Key '{key}' not found"),
                            }
                        }
                        ModuleConfigCmd::Set {
                            key,
                            value,
                            stdin,
                            temp,
                        } => {
                            // Validate key at CLI layer for better user experience
                            module_config::validate_config_key(&key)?;

                            // Read value from stdin or argument
                            let value_str = match value {
                                Some(v) if !stdin => v,
                                _ => {
                                    // Read from stdin
                                    use std::io::Read;
                                    let mut buffer = String::new();
                                    std::io::stdin()
                                        .read_to_string(&mut buffer)
                                        .context("Failed to read from stdin")?;
                                    buffer
                                }
                            };

                            // Validate value
                            module_config::validate_config_value(&value_str)?;

                            let config_type = if temp {
                                module_config::ConfigType::Temp
                            } else {
                                module_config::ConfigType::Persist
                            };
                            module_config::set_config_value(
                                &module_id,
                                &key,
                                &value_str,
                                config_type,
                            )
                        }
                        ModuleConfigCmd::List => {
                            let config = module_config::merge_configs(&module_id)?;
                            if config.is_empty() {
                                println!("No config entries found");
                            } else {
                                for (key, value) in config {
                                    println!("{key}={value}");
                                }
                            }
                            Ok(())
                        }
                        ModuleConfigCmd::Delete { key, temp } => {
                            let config_type = if temp {
                                module_config::ConfigType::Temp
                            } else {
                                module_config::ConfigType::Persist
                            };
                            module_config::delete_config_value(&module_id, &key, config_type)
                        }
                        ModuleConfigCmd::Clear { temp } => {
                            let config_type = if temp {
                                module_config::ConfigType::Temp
                            } else {
                                module_config::ConfigType::Persist
                            };
                            module_config::clear_config(&module_id, config_type)
                        }
                    }
                }
            }
        }
        Commands::Install {
            libadbroot,
            data_path,
        } => utils::install(libadbroot, data_path),
        Commands::Unload => crate::unload::unload(),
        Commands::Uninstall { package_name } => utils::uninstall(&package_name),
        Commands::Sepolicy { command } => match command {
            Sepolicy::Patch { sepolicy } => crate::sepolicy::live_patch(&sepolicy),
            Sepolicy::Apply { file } => crate::sepolicy::apply_file(file),
            Sepolicy::Check { sepolicy } => crate::sepolicy::check_rule(&sepolicy),
        },
        Commands::LateLoad {
            magica,
            allow_shell,
            post_magica,
            kmi,
            package_name,
        } => {
            if let Some(port) = magica {
                return crate::magica::run(port, &package_name, allow_shell).map_err(|e| {
                    error!("Error running magica: {e}");
                    e
                });
            }
            let result = crate::late_load::run(&package_name, kmi, allow_shell);
            if post_magica {
                info!("Restoring adb properties (post-magica cleanup)...");
                if let Err(e) = crate::magica::disable_adb_root() {
                    error!("disable adb root failed: {e}");
                }
            }
            result
        }
        Commands::Services => {
            if ksucalls::get_version() <= 0 {
                info!("KernelSU not available, exiting services");
                std::process::exit(0);
            }
            init_event::on_services();
            Ok(())
        }
        Commands::Sulogd => sulog::run_sulogd(),
        Commands::LuaProbe => crate::lua_probe::run(),
        Commands::Profile { command } => match command {
            Profile::GetSepolicy { package } => crate::profile::get_sepolicy(&package),
            Profile::SetSepolicy { package, policy } => {
                crate::profile::set_sepolicy(&package, policy)
            }
            Profile::GetTemplate { id } => crate::profile::get_template(&id),
            Profile::SetTemplate { id, template } => crate::profile::set_template(&id, template),
            Profile::DeleteTemplate { id } => crate::profile::delete_template(&id),
            Profile::ListTemplates => crate::profile::list_templates(),
        },

        Commands::Feature { command } => match command {
            Feature::Get { id, config } => {
                if config {
                    crate::feature::get_feature_config(&id)
                } else {
                    crate::feature::get_feature(&id)
                }
            }
            Feature::Set { id, value } => crate::feature::set_feature(&id, value),
            Feature::List => {
                crate::feature::list_features();
                Ok(())
            }
            Feature::Check { id } => crate::feature::check_feature(&id),
            Feature::Changes => crate::feature::external_changes(),
            Feature::Load => crate::feature::load_config_and_apply(),
            Feature::Save => crate::feature::save_config(),
        },

        Commands::Debug { command } => match command {
            Debug::SetManager { apk } => debug::set_manager(&apk),
            Debug::GetSign { apk } => {
                let sign = apk_sign::get_apk_signature(&apk)?;
                println!("size: {:#x}, hash: {}", sign.0, sign.1);
                Ok(())
            }
            Debug::Version => {
                println!("Kernel Version: {}", ksucalls::get_version());
                Ok(())
            }
            Debug::Su { global_mnt } => crate::su::grant_root(global_mnt),
            Debug::Test => assets::ensure_binaries(false),
            Debug::ExtractBinary { name, path } => {
                let data = assets::get_asset_data(&name)?;
                utils::ensure_binary(&path, &data, false)
            }
            Debug::Mark { command } => match command {
                MarkCommand::Get { pid } => debug::mark_get(pid),
                MarkCommand::Mark { pid } => debug::mark_set(pid),
                MarkCommand::Unmark { pid } => debug::mark_unset(pid),
                MarkCommand::Refresh => debug::mark_refresh(),
            },
            Debug::Sulogd => sulog::ensure_sulogd_running(),
            Debug::Info => {
                let info = ksucalls::get_info();
                println!("version: {}", info.version);
                if let Some(full_version) = ksucalls::get_full_version() {
                    println!("full_version: {full_version}");
                }
                println!("flags: 0x{:x}", info.flags);
                println!("uapi_version: {}", info.uapi_version);
                println!("features: 0x{:x}", info.features);
                println!("lkm: {}", ksucalls::is_lkm());
                println!(
                    "bundled: {}",
                    (info.flags & ksu_uapi::KSU_GET_INFO_FLAG_BUNDLED) != 0
                );
                println!("late_load: {}", ksucalls::is_late_load());
                println!("runtime_mode: {}", ksucalls::runtime_mode());
                println!(
                    "pr_build: {}",
                    (info.flags & ksu_uapi::KSU_GET_INFO_FLAG_PR_BUILD) != 0
                );
                Ok(())
            }
            Debug::Package => {
                println!("{}", defs::DEFAULT_PACKAGE_NAME);
                Ok(())
            }
        },

        Commands::BootPatch(boot_patch) => crate::boot_patch::patch(boot_patch),

        Commands::BootInfo { command } => match command {
            BootInfo::CurrentKmi => {
                let kmi = crate::boot_patch::get_current_kmi()?;
                println!("{kmi}");
                // return here to avoid printing the error message
                return Ok(());
            }
            BootInfo::SupportedKmis => {
                let kmi = crate::assets::list_supported_kmi();
                for kmi in &kmi {
                    println!("{kmi}");
                }
                return Ok(());
            }
            BootInfo::IsAbDevice => {
                let val = crate::utils::getprop("ro.build.ab_update")
                    .unwrap_or_else(|| String::from("false"));
                let is_ab = val.trim().to_lowercase() == "true";
                println!("{}", if is_ab { "true" } else { "false" });
                return Ok(());
            }
            BootInfo::DefaultPartition => {
                let kmi = crate::boot_patch::get_current_kmi().unwrap_or_else(|_| String::new());
                let name = crate::boot_patch::choose_boot_partition(&kmi, false, &None);
                println!("{name}");
                return Ok(());
            }
            BootInfo::SlotSuffix { ota } => {
                let suffix = crate::boot_patch::get_slot_suffix(ota);
                println!("{suffix}");
                return Ok(());
            }
            BootInfo::AvailablePartitions => {
                let parts = crate::boot_patch::list_available_partitions();
                for p in &parts {
                    println!("{p}");
                }
                return Ok(());
            }
            BootInfo::KernelFacts => {
                println!("{}", serde_json::to_string(&crate::boot_facts::collect())?);
                return Ok(());
            }
        },
        Commands::BootRestore(boot_restore) => crate::boot_patch::restore(boot_restore),
        Commands::BootPatchV2(patch) => crate::lkm_image::patch_boot(&patch),
        Commands::Resetprop { args } => {
            let mut full_args = vec!["resetprop".to_string()];
            full_args.extend(args);
            crate::resetprop::resetprop_main(&full_args)
        }

        Commands::Kernel { command } => match command {
            Kernel::NukeExt4Sysfs { mnt } => ksucalls::nuke_ext4_sysfs(&mnt),
            Kernel::Umount { command } => match command {
                UmountOp::List { json } => {
                    let entries = ksucalls::umount_list()?;
                    if json {
                        println!(
                            "{}",
                            serde_json::to_string(
                                &entries
                                    .iter()
                                    .map(|entry| serde_json::json!({
                                        "path": entry.path,
                                        "flags": entry.flags,
                                    }))
                                    .collect::<Vec<_>>()
                            )?
                        );
                    } else if entries.is_empty() {
                        println!("No umount mount points registered");
                    } else {
                        println!("MOUNT POINT\tFLAGS");
                        for entry in entries {
                            println!("{}\t{}", entry.path, entry.flags);
                        }
                    }
                    Ok(())
                }
                UmountOp::Add { mnt, flags } => ksucalls::umount_list_add(&mnt, flags),
                UmountOp::Del { mnt } => ksucalls::umount_list_del(&mnt),
                UmountOp::Wipe => ksucalls::umount_list_wipe(),
            },
            Kernel::NotifyModuleMounted => {
                ksucalls::report_module_mounted();
                Ok(())
            }
        },
        Commands::UmountConfig { command } => match command {
            UmountConfig::List => {
                println!("{}", serde_json::to_string_pretty(&umount_config::list()?)?);
                Ok(())
            }
            UmountConfig::Add { path, flags } => {
                let outcome = umount_config::add(&path, flags)?;
                if outcome.configured {
                    println!("Saved custom mount point");
                } else {
                    println!("Custom mount point was already saved");
                }
                if outcome.kernel_applied {
                    println!("Applied to future app processes");
                } else {
                    println!("Kernel entry already existed; existing flags were kept");
                }
                Ok(())
            }
            UmountConfig::Del { path } => {
                if umount_config::remove(&path)? {
                    println!("Removed from custom configuration; this boot may still unmount it");
                } else {
                    println!("Custom mount point was not configured");
                }
                Ok(())
            }
            UmountConfig::Clear => {
                umount_config::clear()?;
                println!("Cleared custom mount point configuration");
                Ok(())
            }
            UmountConfig::Apply => {
                let report = umount_config::apply()?;
                println!(
                    "Applied {} custom mount points ({} already present, {} failed)",
                    report.applied, report.existing, report.failed
                );
                if report.failed > 0 {
                    bail!("{} custom mount points could not be applied", report.failed);
                }
                Ok(())
            }
        },
        Commands::Initrc { command } => match command {
            Initrc::Refresh => regenerate_preinit(),
        },
        Commands::Mount { command } => match command {
            Mount::Status { json } => crate::magic_mount::print_status(json),
            Mount::SetMode { mode } => crate::magic_mount::set_mode(&mode),
            Mount::Capture { action, seconds } => crate::mount_capture::command(&action, seconds),
        },
        Commands::Nomount { command } => match command {
            Nomount::Status { json } => {
                let status = crate::nomount::Status::collect()?;
                crate::nomount::log_probe(&status.probe);
                status.print(json)
            }
            Nomount::Inject {
                dry_run,
                json,
                verbose,
            } => crate::nomount::inject(dry_run, json, verbose),
            Nomount::List { json } => crate::nomount::print_rules(json),
            Nomount::Clear => crate::nomount::clear_rules(),
            Nomount::HotLoad { id } => {
                let applied = crate::nomount::hot_load(&id)?;
                println!("rules_applied={applied}");
                Ok(())
            }
            Nomount::HotUnload { id } => {
                let removed = crate::nomount::hot_unload(&id)?;
                println!("rules_removed={removed}");
                Ok(())
            }
            Nomount::Uid { command } => match command {
                NomountUid::List { json } => crate::nomount::uid_edit(None, &[], json),
                NomountUid::Set { uids } => {
                    crate::nomount::uid_edit(Some(crate::nomount::UidEdit::Set), &uids, false)
                }
                NomountUid::Add { uids } => {
                    crate::nomount::uid_edit(Some(crate::nomount::UidEdit::Add), &uids, false)
                }
                NomountUid::Del { uids } => {
                    crate::nomount::uid_edit(Some(crate::nomount::UidEdit::Del), &uids, false)
                }
                NomountUid::Isolated { state } => {
                    let on = match state.as_str() {
                        "on" | "1" | "true" => true,
                        "off" | "0" | "false" => false,
                        other => {
                            anyhow::bail!("invalid isolated state {other:?}; expected on or off")
                        }
                    };
                    crate::nomount::uid_edit(
                        Some(crate::nomount::UidEdit::Isolated(on)),
                        &[],
                        false,
                    )
                }
            },
        },
        Commands::Dynamic { command } => match command {
            Dynamic::GetSign { apk, uid, json } => {
                crate::dynamic_manager::get_sign(apk.as_deref(), uid, json)
            }
            Dynamic::SetHash { size, hash } => crate::dynamic_manager::set_hash(&size, &hash),
            Dynamic::SetApk { apk, version_code } => {
                crate::dynamic_manager::set_apk(&apk, version_code)
            }
            Dynamic::Compat { uid, update } => {
                crate::dynamic_manager::compat(uid, update.as_deref())
            }
            Dynamic::SetUid { uid } => crate::dynamic_manager::set_uid(uid),
            Dynamic::Grant { uid } => crate::dynamic_manager::grant(uid),
            Dynamic::Ungrant { uid } => crate::dynamic_manager::ungrant(uid),
            Dynamic::List { json } => crate::dynamic_manager::list(json),
            Dynamic::Del { size, hash } => crate::dynamic_manager::del(&size, &hash),
            Dynamic::Clear => crate::dynamic_manager::clear(),
        },
    };

    if let Err(e) = &result {
        log::error!("Error: {e:?}");
    }
    result
}
