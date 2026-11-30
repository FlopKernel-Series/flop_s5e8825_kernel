//! FinaSU-owned SUSFS management. Never installs ksu_susfs or edits module configs.
#![cfg_attr(not(target_os = "android"), allow(dead_code))]
mod abi;
mod apply;
mod legacy;
mod model;
mod store;

use anyhow::{Context, Result, bail};
use serde::Serialize;
use std::fs::{File, OpenOptions};
use std::io::Read;
use std::os::unix::fs::OpenOptionsExt;

pub use model::Config;

#[derive(Clone, Copy, Default, PartialEq, Eq, Serialize)]
pub struct UnameProviderState {
    pub applied: bool,
    pub scheduled: bool,
    pub uncertain: bool,
}

impl UnameProviderState {
    pub const fn blocks_uts(self) -> bool {
        self.applied
    }

    pub const fn needs_boot_resolution(self) -> bool {
        self.scheduled || self.uncertain
    }

    pub const fn known_not_applied(self) -> bool {
        !self.applied && !self.uncertain
    }
}

#[derive(Clone)]
pub struct UnameTakeoverSnapshot {
    config: Config,
    state: store::State,
    applied: Option<model::Uname>,
}

#[derive(Debug, Clone, clap::Subcommand)]
pub enum Command {
    /// Query the root-only control ABI and the FinaSU management state
    Status,
    /// Export the independent, versioned FinaSU configuration
    Export,
    /// Validate and atomically save JSON from stdin; does not apply it
    Import,
    /// Validate and normalize JSON from stdin without writing it
    Preview,
    /// Apply supported live operations; never fabricates pre-mount kstat
    Apply,
    /// Begin an ownership switch; confirmation is required after a reboot
    Switch { target: String },
    /// Confirm the pending switch after checking external writers and runtime state
    ConfirmSwitch,
    /// Cancel a pending ownership switch
    CancelSwitch,
    /// Restore the schema 1 backup after first backing up the current configuration
    RestoreSchema1,
}

#[derive(Debug, Clone, Serialize)]
pub struct Detection {
    pub status: &'static str,
    pub version: String,
    pub variant: String,
    pub implementation: &'static str,
    /// Whether the reported version is in the audited set. Annotation only:
    /// it never decides writability, only what the UI says about it.
    pub audited: bool,
    pub features: Vec<String>,
    pub proc_nodes: Vec<String>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
pub struct Capabilities {
    pub supported: Vec<&'static str>,
    pub avc_spoof_unconfirmed: bool,
    pub static_kstat_fields: Vec<&'static str>,
    pub redirect_uid_schemes: Vec<u32>,
}

fn capabilities(detection: &Detection) -> Capabilities {
    let kstat = detection.supports("CONFIG_KSU_SUSFS_SUS_KSTAT");
    let static_supported = abi::static_kstat_profile(detection);
    let redirect = detection.supports("CONFIG_KSU_SUSFS_OPEN_REDIRECT");
    let mut supported = Vec::new();
    for (enabled, name) in [
        (
            detection.supports("CONFIG_KSU_SUSFS_SUS_MOUNT"),
            "hide_mounts",
        ),
        (detection.supports("CONFIG_KSU_SUSFS_ENABLE_LOG"), "logging"),
        (detection.proc("susfs_avc_spoof"), "avc_spoof"),
        (detection.supports("CONFIG_KSU_SUSFS_SPOOF_UNAME"), "uname"),
        (
            detection.supports("CONFIG_KSU_SUSFS_SPOOF_CMDLINE_OR_BOOTCONFIG"),
            "cmdline",
        ),
        (detection.supports("CONFIG_KSU_SUSFS_SUS_PATH"), "path"),
        (detection.supports("CONFIG_KSU_SUSFS_SUS_MAP"), "map"),
        (kstat, "dynamic_kstat"),
        (detection.full_clone(), "full_clone"),
        (static_supported, "static_kstat"),
        (redirect, "redirect"),
        (
            detection.supports("CONFIG_KSU_SUSFS_PRIORITY_UID_FILTER"),
            "priority_uid_filter",
        ),
        (detection.proc("susfs_hide_modules"), "hidden_modules"),
        (detection.proc("susfs_hide_mounts"), "mount_prefixes"),
    ] {
        if enabled {
            supported.push(name);
        }
    }
    Capabilities {
        supported,
        avc_spoof_unconfirmed: detection.status == "compatible"
            && !detection.proc("susfs_avc_spoof"),
        static_kstat_fields: abi::static_kstat_fields(static_supported),
        redirect_uid_schemes: detection.redirect_uid_schemes().to_vec(),
    }
}

impl Detection {
    pub fn supports(&self, feature: &str) -> bool {
        self.status == "compatible" && self.features.iter().any(|f| f == feature)
    }

    pub fn proc(&self, node: &str) -> bool {
        self.status == "compatible" && self.proc_nodes.iter().any(|n| n == node)
    }

    fn full_clone(&self) -> bool {
        self.supports("CONFIG_KSU_SUSFS_SUS_KSTAT")
            && (self.proc("susfs_kstat") || self.kstat_add_accepts_clone_flags())
    }

    fn kstat_add_accepts_clone_flags(&self) -> bool {
        matches!(self.variant.as_str(), "GKI" | "NON-GKI")
            && !self
                .features
                .iter()
                .any(|feature| feature == "SUSFS_LKM_MODULES")
    }

    fn redirect_uid_schemes(&self) -> &'static [u32] {
        if self.supports("CONFIG_KSU_SUSFS_OPEN_REDIRECT") {
            &[0, 1, 2, 3, 4]
        } else {
            &[]
        }
    }
}

pub const PROC_NODES: [&str; 7] = [
    "susfs_kstat",
    "susfs_open_redirect",
    "susfs_enable_log",
    "susfs_avc_spoof",
    "susfs_hide_modules",
    "susfs_hide_mounts",
    "susfs_path",
];

fn open_proc_control(node: &str) -> Result<File> {
    let file = OpenOptions::new()
        .write(true)
        .custom_flags(libc::O_NOFOLLOW | libc::O_NONBLOCK)
        .open(format!("/proc/{node}"))?;
    if rustix::fs::fstatfs(&file)?.f_type != rustix::fs::PROC_SUPER_MAGIC
        || !file.metadata()?.is_file()
    {
        bail!("Not a SUSFS proc control: {node}");
    }
    Ok(file)
}

fn query<const N: usize>(command: u32) -> (i32, Option<String>) {
    let mut payload = abi::Text::<N>::empty();
    abi::call(command, &mut payload);
    (payload.err, abi::string(&payload.text))
}

fn classify(
    version: &(i32, Option<String>),
    features: &(i32, Option<String>),
    variant: &(i32, Option<String>),
) -> Detection {
    let detected = version.0 != 126 || features.0 != 126 || variant.0 != 126;
    let tokens: Vec<String> = features
        .1
        .as_deref()
        .unwrap_or_default()
        .lines()
        .map(str::trim)
        .filter(|s| !s.is_empty())
        .map(str::to_owned)
        .collect();
    // Audited releases; other versions are annotated rather than rejected.
    // A passing probe does not verify payload layout: only the per-write err
    // reports whether a write was accepted.
    let audited = matches!(version.1.as_deref(), Some("v2.3.0" | "v2.4.0"));
    // GKI-LKM reports the same layout under a different variant string (r18.4).
    // Writability needs all three queries, a known variant, and a clean token shape.
    let compatible = version.0 == 0
        && features.0 == 0
        && variant.0 == 0
        && matches!(variant.1.as_deref(), Some("GKI" | "NON-GKI" | "GKI-LKM"))
        && !tokens.is_empty()
        && tokens
            .iter()
            .all(|s| s == "SUSFS_LKM_MODULES" || s.starts_with("CONFIG_KSU_SUSFS_"));
    let lkm = tokens.iter().any(|s| s == "SUSFS_LKM_MODULES");
    Detection {
        status: if !detected {
            "not_detected"
        } else if compatible {
            "compatible"
        } else {
            "unknown_protocol"
        },
        version: version.1.clone().unwrap_or_default(),
        variant: variant.1.clone().unwrap_or_default(),
        implementation: if lkm {
            "lkm"
        } else if compatible {
            "builtin"
        } else {
            "unknown"
        },
        audited,
        features: tokens,
        proc_nodes: Vec::new(),
    }
}

pub fn detect() -> Detection {
    if unsafe { libc::geteuid() } != 0 {
        return Detection {
            status: "root_unavailable",
            version: String::new(),
            variant: String::new(),
            implementation: "unknown",
            audited: false,
            features: Vec::new(),
            proc_nodes: Vec::new(),
        };
    }
    let mut detection = classify(
        &query::<16>(0x0005_55e1),
        &query::<8192>(0x0005_55e2),
        &query::<16>(0x0005_55e3),
    );
    if detection.status == "compatible" {
        detection.proc_nodes = PROC_NODES
            .iter()
            .filter(|node| open_proc_control(node).is_ok())
            .map(|node| (*node).to_owned())
            .collect();
    }
    detection
}

pub fn lock_store() -> Result<store::Lock> {
    store::lock()
}

pub fn uname_provider_state() -> Result<UnameProviderState> {
    let ownership = store::read_ownership()?;
    let detection = detect();
    if detection.status == "not_detected" {
        return Ok(UnameProviderState::default());
    }
    if detection.status != "compatible" {
        return Ok(UnameProviderState {
            uncertain: true,
            ..UnameProviderState::default()
        });
    }
    if !detection.supports("CONFIG_KSU_SUSFS_SPOOF_UNAME") {
        return Ok(UnameProviderState::default());
    }
    let config = store::read_config()?;
    let state = store::read_state()?;
    let mut provider = uname_provider(&config, &state);
    if ownership.require_builtin().is_err() {
        provider.scheduled = false;
        provider.uncertain = true;
    }
    Ok(provider)
}

fn uname_provider(config: &Config, state: &store::State) -> UnameProviderState {
    let applied = state
        .applied
        .get("uname")
        .and_then(|value| serde_json::from_str::<model::Uname>(value).ok())
        .is_some_and(|uname| !uname.is_default());
    UnameProviderState {
        applied,
        scheduled: config.automatic
            && config
                .settings
                .uname
                .as_ref()
                .is_some_and(|uname| !uname.is_default()),
        uncertain: state.uncertain.contains_key("uname"),
    }
}

pub fn uname_takeover_snapshot() -> Result<UnameTakeoverSnapshot> {
    store::read_ownership()?.require_builtin()?;
    let detection = detect();
    if !detection.supports("CONFIG_KSU_SUSFS_SPOOF_UNAME") {
        bail!("SUSFS uname spoofing is unavailable");
    }
    let config = store::read_config()?;
    let state = store::read_state()?;
    let provider = uname_provider(&config, &state);
    if !(provider.applied || provider.uncertain || provider.scheduled) {
        bail!("SUSFS uname provider is not active or scheduled");
    }
    let applied = state
        .applied
        .get("uname")
        .and_then(|value| serde_json::from_str::<model::Uname>(value).ok());
    Ok(UnameTakeoverSnapshot {
        config,
        state,
        applied,
    })
}

fn set_uname_runtime(release: &str, version: &str) -> Result<()> {
    let detection = detect();
    if !detection.supports("CONFIG_KSU_SUSFS_SPOOF_UNAME") {
        bail!("SUSFS uname spoofing is unavailable");
    }
    let mut payload = abi::Uname {
        release: abi::bytes(release)?,
        version: abi::bytes(version)?,
        err: 126,
    };
    abi::call(0x0005_5590, &mut payload);
    abi::checked(payload.err)
}

pub fn take_uname_provider(snapshot: &UnameTakeoverSnapshot) -> Result<()> {
    store::read_ownership()?.require_builtin()?;
    let mut config = snapshot.config.clone();
    config.settings.uname = None;
    store::write_config(&config).context("Persist SUSFS provider handoff")?;
    set_uname_runtime("default", "default").context("Reset SUSFS uname runtime")?;

    let mut state = store::read_state()?;
    state.applied.remove("uname");
    state.uncertain.remove("uname");
    state.failures.remove("uname");
    state.pending_reboot.retain(|key| key != "uname");
    store::write_state(&state).context("Persist SUSFS uname state handoff")
}

pub fn restore_uname_provider(snapshot: &UnameTakeoverSnapshot) -> Result<()> {
    store::read_ownership()?.require_builtin()?;
    let mut residuals = Vec::new();
    if let Err(error) = store::write_config(&snapshot.config) {
        residuals.push(format!("config:{error:#}"));
    }
    let runtime = snapshot.applied.as_ref().map_or_else(
        || set_uname_runtime("default", "default"),
        |uname| set_uname_runtime(&uname.release, &uname.version),
    );
    if let Err(error) = runtime {
        residuals.push(format!("runtime:{error:#}"));
    }
    if let Err(error) = store::write_state(&snapshot.state) {
        residuals.push(format!("state:{error:#}"));
    }
    if residuals.is_empty() {
        Ok(())
    } else {
        bail!("SUSFS uname restore residuals: {}", residuals.join(","));
    }
}

#[cfg(target_os = "android")]
fn uts_provider_active() -> Result<bool> {
    crate::uts_view::provider_active()
}

#[cfg(not(target_os = "android"))]
fn uts_provider_active() -> Result<bool> {
    Ok(false)
}

fn uname_conflicts(config: &Config, uts_active: bool) -> bool {
    config
        .settings
        .uname
        .as_ref()
        .is_some_and(|uname| !uname.is_default())
        && uts_active
}

fn uts_arbitration_active(config: &Config, query: impl FnOnce() -> Result<bool>) -> Result<bool> {
    if config
        .settings
        .uname
        .as_ref()
        .is_some_and(|uname| !uname.is_default())
    {
        query()
    } else {
        Ok(false)
    }
}

fn status_receipt(status: &str) -> Result<serde_json::Value> {
    let state = store::read_state()?;
    let mut failures = state.failures.clone();
    for key in state.uncertain.keys() {
        failures.insert(
            key.clone(),
            "Previous operation result is unknown; reboot and verify the provider before retrying"
                .to_owned(),
        );
    }
    let skipped: std::collections::BTreeMap<_, _> = state
        .skipped
        .iter()
        .map(|(key, value)| (key.clone(), value.reason.clone()))
        .collect();
    Ok(serde_json::json!({
        "status": status,
        "applied": state.applied.keys().collect::<Vec<_>>(),
        "failures": failures,
        "skipped": skipped,
        "deferred": Vec::<String>::new(),
        "pending_reboot": state.pending_reboot,
    }))
}

fn apply_with_uts_arbitration(
    config: &Config,
    detection: &Detection,
    stage: apply::Stage,
    uts_active: bool,
) -> Result<apply::Report> {
    let defer_uname = uname_conflicts(config, uts_active);
    let mut effective = config.clone();
    if defer_uname {
        effective.settings.uname = None;
    }
    let mut report = apply::apply(&effective, detection, stage)?;
    if defer_uname {
        report.deferred.push("uname".to_owned());
        if matches!(report.status, "applied" | "saved") {
            report.status = "deferred";
        }
    }
    Ok(report)
}

pub fn run(command: Command) -> Result<()> {
    if unsafe { libc::geteuid() } != 0 {
        bail!("Root is required for SUSFS management");
    }
    match command {
        Command::Status => {
            let detection = detect();
            let capabilities = capabilities(&detection);
            let ownership = store::read_ownership();
            let uname_provider = uname_provider_state().unwrap_or_else(|_| UnameProviderState {
                uncertain: true,
                ..UnameProviderState::default()
            });
            let config = store::read_config().and_then(|config| {
                let ownership = store::read_ownership()?;
                let boot_id = std::fs::read_to_string("/proc/sys/kernel/random/boot_id")?;
                let switch_ready = ownership
                    .pending
                    .as_ref()
                    .is_some_and(|p| p.may_confirm(boot_id.trim()));
                let summary = match uts_arbitration_active(&config, uts_provider_active) {
                    Ok(uts_active) => {
                        store::summary_with_deferred(&config, uname_conflicts(&config, uts_active))?
                    }
                    Err(_) => "unknown",
                };
                let receipt = status_receipt(summary)?;
                Ok((config, summary, ownership, switch_ready, receipt))
            });
            let status = match config {
                Ok((config, summary, ownership, switch_ready, receipt)) => serde_json::json!({
                    "detection": detection, "automatic": config.automatic,
                    "ownership": ownership,
                    "switch_ready": switch_ready,
                    "capabilities": capabilities,
                    "static_kstat_supported": capabilities.supported.contains(&"static_kstat"),
                    "management": summary, "config_error": null,
                    "configured": store::config_exists(),
                    "receipt": receipt,
                    "schema1_backup_available": store::schema1_backup_available(),
                    "uname_applied": uname_provider.applied,
                    "uname_scheduled": uname_provider.scheduled,
                    "uname_uncertain": uname_provider.uncertain,
                }),
                Err(error) => serde_json::json!({
                    "detection": detection, "automatic": false, "management": "failed",
                    "config_error": error.to_string(),
                    "ownership": ownership.ok(),
                    "capabilities": capabilities,
                    "static_kstat_supported": capabilities.supported.contains(&"static_kstat"),
                    "configured": store::config_exists(),
                    "schema1_backup_available": store::schema1_backup_available(),
                    "uname_applied": uname_provider.applied,
                    "uname_scheduled": uname_provider.scheduled,
                    "uname_uncertain": uname_provider.uncertain,
                }),
            };
            println!("{status}");
        }
        Command::Export => println!("{}", serde_json::to_string_pretty(&store::read_config()?)?),
        Command::Import => {
            let mut input = String::new();
            std::io::stdin()
                .take((model::MAX_CONFIG + 1) as u64)
                .read_to_string(&mut input)?;
            let (config, migration) = Config::parse_with_migration(&input)?;
            let _lock = store::lock()?;
            store::read_ownership()?.require_builtin()?;
            if migration.is_some() {
                store::backup_source(&input).context("Back up imported source configuration")?;
            }
            store::write_config(&config)?;
            println!(
                "{}",
                serde_json::json!({
                    "status": "saved",
                    "management": store::summary(&config)?,
                    "migrated": migration.is_some(),
                    "warnings": migration.map_or_default(|value| value.warnings),
                })
            );
        }
        Command::Preview => {
            let mut input = String::new();
            std::io::stdin()
                .take((model::MAX_CONFIG + 1) as u64)
                .read_to_string(&mut input)?;
            let (config, migration) = Config::parse_with_migration(&input)?;
            println!(
                "{}",
                serde_json::json!({
                    "config": config,
                    "migrated": migration.is_some(),
                    "warnings": migration.map_or_default(|value| value.warnings),
                })
            );
        }
        Command::Apply => {
            // UTS transactions take this store lock before changing either
            // provider. Holding it here serializes arbitration without making
            // unrelated SUSFS operations depend on UTS config storage.
            let _lock = store::lock()?;
            store::read_ownership()?.require_builtin()?;
            let config = store::read_config()?;
            let uts_active = uts_arbitration_active(&config, uts_provider_active)?;
            let result =
                apply_with_uts_arbitration(&config, &detect(), apply::Stage::Live, uts_active)?;
            println!("{}", serde_json::to_string(&result)?);
        }
        Command::Switch { target } => {
            let target = match target.as_str() {
                "builtin" => model::ManagementMode::Builtin,
                "external" => model::ManagementMode::External,
                _ => bail!("Expected builtin or external"),
            };
            let _lock = store::lock()?;
            let mut ownership = store::read_ownership()?;
            let boot_id = std::fs::read_to_string("/proc/sys/kernel/random/boot_id")?
                .trim()
                .to_owned();
            ownership.begin(target, &boot_id)?;
            store::backup_for_switch().context("Back up SUSFS configuration before switching")?;
            store::write_ownership(&ownership)?;
            println!("{}", serde_json::to_string(&ownership)?);
        }
        Command::ConfirmSwitch => {
            let _lock = store::lock()?;
            let mut ownership = store::read_ownership()?;
            let boot_id = std::fs::read_to_string("/proc/sys/kernel/random/boot_id")?;
            ownership.confirm(boot_id.trim())?;
            store::write_ownership(&ownership)?;
            println!("{}", serde_json::to_string(&ownership)?);
        }
        Command::CancelSwitch => {
            let _lock = store::lock()?;
            let mut ownership = store::read_ownership()?;
            ownership.cancel()?;
            store::write_ownership(&ownership)?;
            println!("{}", serde_json::to_string(&ownership)?);
        }
        Command::RestoreSchema1 => {
            let _lock = store::lock()?;
            store::read_ownership()?.require_builtin()?;
            let config = store::restore_schema1_backup()?;
            println!(
                "{}",
                serde_json::json!({"status": "saved", "management": store::summary(&config)?})
            );
        }
    }
    Ok(())
}

pub fn boot(stage: &str) {
    let phase = match stage {
        "pre-mount" => apply::Stage::PreMount,
        "pre-mount-late" => apply::Stage::LatePreMount,
        "post-mount" => apply::Stage::PostMount,
        "service" | "boot-completed" => apply::Stage::Deferred,
        _ => return,
    };
    let result = (|| -> Result<()> {
        // Keep the shared provider state stable for this transaction. UTS
        // commits take the same lock, so a separate UTS config lock would only
        // duplicate serialization and couple SUSFS to UTS file permissions.
        let _lock = store::lock().context("Lock SUSFS state")?;
        let config = store::read_config().context("Read SUSFS configuration")?;
        if store::read_ownership()?.require_builtin().is_err() {
            return Ok(());
        }
        if !config.automatic || safe_mode() {
            return Ok(());
        }
        let uts_active =
            uts_arbitration_active(&config, uts_provider_active).context("Check UTS provider")?;
        let report = apply_with_uts_arbitration(&config, &detect(), phase, uts_active)
            .context("Apply SUSFS operations")?;
        log::info!("SUSFS {stage}: {}", serde_json::to_string(&report)?);
        Ok(())
    })();
    if let Err(error) = result {
        log::warn!("SUSFS {stage} apply: {error:#}");
    }
    #[cfg(target_os = "android")]
    if phase == apply::Stage::Deferred {
        crate::uts_view::resume_after_susfs();
    }
}

fn safe_mode() -> bool {
    #[cfg(target_os = "android")]
    {
        crate::utils::is_safe_mode()
    }
    #[cfg(not(target_os = "android"))]
    {
        true
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    fn response(value: &str) -> (i32, Option<String>) {
        (0, Some(value.to_owned()))
    }
    #[test]
    fn detection_requires_all_queries_and_protocol_shape() {
        let absent = (126, Some(String::new()));
        assert_eq!(classify(&absent, &absent, &absent).status, "not_detected");
        assert_eq!(
            classify(&response("v2.3.0"), &absent, &absent).status,
            "unknown_protocol"
        );
        let unaudited = classify(
            &response("v9.0.0"),
            &response("CONFIG_KSU_SUSFS_SUS_PATH"),
            &response("GKI"),
        );
        assert_eq!(unaudited.status, "compatible");
        assert!(!unaudited.audited);
        let builtin = classify(
            &response("v2.3.0"),
            &response("CONFIG_KSU_SUSFS_SUS_PATH"),
            &response("GKI"),
        );
        assert_eq!(builtin.implementation, "builtin");
        assert!(builtin.audited);
        let lkm = classify(
            &response("v2.3.0"),
            &response("SUSFS_LKM_MODULES\nCONFIG_KSU_SUSFS_SUS_PATH"),
            &response("GKI-LKM"),
        );
        assert_eq!(lkm.status, "compatible");
        assert_eq!(lkm.implementation, "lkm");
        assert_eq!(lkm.variant, "GKI-LKM");
        assert!(!lkm.proc("susfs_kstat"));
        assert_eq!(
            classify(
                &response("v2.3.0"),
                &response("SUSFS_LKM_MODULES\nCONFIG_KSU_SUSFS_SUS_PATH"),
                &response("GKI-LKM-NEXT")
            )
            .status,
            "unknown_protocol"
        );
    }

    #[test]
    fn every_query_must_succeed_on_its_own() {
        let features = response("CONFIG_KSU_SUSFS_SUS_PATH");
        let failed = (1, Some(String::new()));
        assert_eq!(
            classify(&failed, &features, &response("GKI")).status,
            "unknown_protocol"
        );
        assert_eq!(
            classify(&response("v2.4.0"), &failed, &response("GKI")).status,
            "unknown_protocol"
        );
        assert_eq!(
            classify(&response("v2.4.0"), &features, &failed).status,
            "unknown_protocol"
        );
        assert_eq!(
            classify(&response("v2.4.0"), &response(""), &response("GKI")).status,
            "unknown_protocol"
        );
    }

    #[test]
    fn audited_protocol_set_accepts_v2_3_0_and_v2_4_0() {
        let features = response("CONFIG_KSU_SUSFS_SUS_PATH\nCONFIG_KSU_SUSFS_SUS_KSTAT");
        let v240 = classify(&response("v2.4.0"), &features, &response("GKI"));
        assert_eq!(v240.status, "compatible");
        assert_eq!(v240.implementation, "builtin");
        assert!(v240.audited);
        assert!(!capabilities(&v240).supported.is_empty());
        let v250 = classify(&response("v2.5.0"), &features, &response("GKI"));
        assert_eq!(v250.status, "compatible");
        assert!(!v250.audited);
        assert_eq!(
            classify(
                &response("v2.4.0"),
                &response("CONFIG_KSU_SUSFS_SUS_PATH\nSUS_PATH"),
                &response("GKI")
            )
            .status,
            "unknown_protocol"
        );
    }

    #[test]
    fn unaudited_version_keeps_the_lkm_implementation() {
        let detection = classify(
            &response("v2.5.0"),
            &response("SUSFS_LKM_MODULES\nCONFIG_KSU_SUSFS_SUS_KSTAT"),
            &response("GKI-LKM"),
        );
        assert_eq!(detection.status, "compatible");
        assert!(!detection.audited);
        assert_eq!(detection.implementation, "lkm");
        assert!(detection.supports("CONFIG_KSU_SUSFS_SUS_KSTAT"));
    }

    #[test]
    fn priority_uid_filter_requires_compatible_protocol_and_feature() {
        for (variant, features) in [
            ("GKI", "CONFIG_KSU_SUSFS_PRIORITY_UID_FILTER"),
            (
                "GKI-LKM",
                "SUSFS_LKM_MODULES\nCONFIG_KSU_SUSFS_PRIORITY_UID_FILTER",
            ),
        ] {
            let mut detection =
                classify(&response("v2.4.0"), &response(features), &response(variant));
            assert!(
                capabilities(&detection)
                    .supported
                    .contains(&"priority_uid_filter")
            );

            detection.status = "unknown_protocol";
            assert!(
                !capabilities(&detection)
                    .supported
                    .contains(&"priority_uid_filter")
            );
        }

        let old_lkm = classify(
            &response("v2.3.0"),
            &response("SUSFS_LKM_MODULES\nCONFIG_KSU_SUSFS_SUS_PATH"),
            &response("GKI-LKM"),
        );
        assert!(
            !capabilities(&old_lkm)
                .supported
                .contains(&"priority_uid_filter")
        );
    }

    #[test]
    fn capability_profile_tracks_provider_controls() {
        let builtin = Detection {
            status: "compatible",
            version: "v2.3.0".to_owned(),
            variant: "GKI".to_owned(),
            implementation: "builtin",
            audited: true,
            features: vec![
                "CONFIG_KSU_SUSFS_SUS_PATH".to_owned(),
                "CONFIG_KSU_SUSFS_SUS_KSTAT".to_owned(),
                "CONFIG_KSU_SUSFS_OPEN_REDIRECT".to_owned(),
            ],
            proc_nodes: Vec::new(),
        };
        let builtin_capabilities = capabilities(&builtin);
        assert!(builtin_capabilities.supported.contains(&"path"));
        assert!(builtin_capabilities.supported.contains(&"dynamic_kstat"));
        assert!(builtin_capabilities.supported.contains(&"full_clone"));
        assert!(builtin.kstat_add_accepts_clone_flags());
        assert!(!builtin_capabilities.supported.contains(&"avc_spoof"));
        assert!(builtin_capabilities.avc_spoof_unconfirmed);
        assert_eq!(builtin_capabilities.redirect_uid_schemes, [0, 1, 2, 3, 4]);
        assert!(!builtin_capabilities.supported.contains(&"hidden_modules"));
        assert!(builtin_capabilities.supported.contains(&"static_kstat"));
        assert_eq!(builtin_capabilities.static_kstat_fields.len(), 12);

        let mut lkm = Detection {
            implementation: "lkm",
            features: vec![
                "SUSFS_LKM_MODULES".to_owned(),
                "CONFIG_KSU_SUSFS_SUS_KSTAT".to_owned(),
                "CONFIG_KSU_SUSFS_OPEN_REDIRECT".to_owned(),
            ],
            proc_nodes: vec!["susfs_hide_modules".to_owned()],
            ..builtin
        };
        let lkm_capabilities = capabilities(&lkm);
        assert!(!lkm_capabilities.supported.contains(&"full_clone"));
        assert!(!lkm.kstat_add_accepts_clone_flags());
        let mut lkm_variant_only = lkm.clone();
        lkm_variant_only.variant = "GKI-LKM".into();
        lkm_variant_only
            .features
            .retain(|feature| feature != "SUSFS_LKM_MODULES");
        assert!(!lkm_variant_only.full_clone());
        assert!(!lkm_capabilities.supported.contains(&"avc_spoof"));
        assert!(lkm_capabilities.avc_spoof_unconfirmed);
        assert!(lkm_capabilities.supported.contains(&"hidden_modules"));
        assert_eq!(lkm_capabilities.redirect_uid_schemes, [0, 1, 2, 3, 4]);
        assert!(lkm_capabilities.supported.contains(&"static_kstat"));

        lkm.proc_nodes
            .extend(["susfs_kstat".into(), "susfs_avc_spoof".into()]);
        let with_proc = capabilities(&lkm);
        assert!(with_proc.supported.contains(&"full_clone"));
        assert!(with_proc.supported.contains(&"avc_spoof"));
        assert!(!with_proc.avc_spoof_unconfirmed);
    }

    #[test]
    fn uname_requires_exclusive_provider_only_when_saved() {
        let mut config = Config::default();
        assert!(!uname_conflicts(&config, true));
        config.settings.uname = Some(model::Uname {
            release: "default".to_owned(),
            version: "default".to_owned(),
        });
        assert!(!uname_conflicts(&config, true));
        config.settings.uname = Some(model::Uname {
            release: "6.1.0-test".to_owned(),
            version: "#1".to_owned(),
        });
        assert!(uname_conflicts(&config, true));
        assert!(!uname_conflicts(&config, false));
    }

    #[test]
    fn status_reports_saved_uname_as_deferred_while_uts_is_active() {
        let mut config = Config::default();
        let desired = apply::operations(&config).unwrap();
        assert_eq!(
            store::summarize(&store::State::default(), &desired, true),
            "idle"
        );

        config.settings.uname = Some(model::Uname {
            release: "6.1.0-test".to_owned(),
            version: "#1".to_owned(),
        });
        let desired = apply::operations(&config).unwrap();
        assert_eq!(
            store::summarize(&store::State::default(), &desired, true),
            "deferred"
        );
        assert_eq!(
            store::summarize(&store::State::default(), &desired, false),
            "saved"
        );
    }

    #[test]
    fn susfs_without_uname_does_not_query_uts_provider_state() {
        let mut queried = false;
        let active = uts_arbitration_active(&Config::default(), || {
            queried = true;
            Ok(true)
        })
        .unwrap();

        assert!(!queried);
        assert!(!active);

        let mut default_uname = Config::default();
        default_uname.settings.uname = Some(model::Uname {
            release: "default".to_owned(),
            version: "default".to_owned(),
        });
        let active = uts_arbitration_active(&default_uname, || {
            queried = true;
            Ok(true)
        })
        .unwrap();

        assert!(!queried);
        assert!(!active);
    }

    #[test]
    fn only_applied_uname_blocks_the_uts_provider() {
        let saved = UnameProviderState::default();
        let scheduled = UnameProviderState {
            scheduled: true,
            ..UnameProviderState::default()
        };
        let applied = UnameProviderState {
            applied: true,
            scheduled: true,
            uncertain: false,
        };
        let uncertain = UnameProviderState {
            applied: false,
            scheduled: false,
            uncertain: true,
        };

        assert!(!saved.blocks_uts());
        assert!(!saved.needs_boot_resolution());
        assert!(!scheduled.blocks_uts());
        assert!(scheduled.needs_boot_resolution());
        assert!(uncertain.needs_boot_resolution());
        assert!(applied.blocks_uts());
        assert!(saved.known_not_applied());
        assert!(scheduled.known_not_applied());
        assert!(!uncertain.known_not_applied());
        assert!(!applied.known_not_applied());
    }

    #[test]
    fn restored_default_uname_is_not_a_provider() {
        let mut config = Config {
            automatic: true,
            ..Config::default()
        };
        config.settings.uname = Some(model::Uname {
            release: "default".to_owned(),
            version: "default".to_owned(),
        });
        let mut state = store::State::default();
        state.applied.insert(
            "uname".to_owned(),
            serde_json::to_string(config.settings.uname.as_ref().unwrap()).unwrap(),
        );

        let provider = uname_provider(&config, &state);

        assert!(!provider.applied);
        assert!(!provider.scheduled);
        assert!(!provider.blocks_uts());
    }

    #[test]
    fn uts_conflict_defers_only_uname() {
        let mut config = Config {
            automatic: true,
            ..Config::default()
        };
        config.settings.uname = Some(model::Uname {
            release: "6.6.0-spoof".to_owned(),
            version: "#1".to_owned(),
        });
        config.settings.hide_mounts = Some(true);

        let mut effective = config.clone();
        let defer_uname = uname_conflicts(&config, true);
        if defer_uname {
            effective.settings.uname = None;
        }

        assert!(defer_uname);
        assert_eq!(effective.settings.hide_mounts, Some(true));
        assert!(effective.settings.uname.is_none());
        assert!(config.settings.uname.is_some());
    }
}
