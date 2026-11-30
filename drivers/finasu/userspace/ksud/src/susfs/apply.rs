use super::{
    Config, Detection, abi,
    model::Rule,
    store::{self, State},
};
use anyhow::{Context, Result, bail};
use serde::Serialize;
use std::{collections::BTreeMap, fs, io::Write, os::unix::fs::MetadataExt};

#[derive(Clone, Copy, PartialEq, Eq)]
pub enum Stage {
    Live,
    PreMount,
    LatePreMount,
    PostMount,
    Deferred,
}

#[derive(Serialize)]
pub struct Report {
    pub status: &'static str,
    pub applied: Vec<String>,
    pub failures: BTreeMap<String, String>,
    pub skipped: BTreeMap<String, String>,
    pub deferred: Vec<String>,
    pub pending_reboot: Vec<String>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
enum Outcome {
    Applied,
    Deferred,
    Skipped(String),
}

pub fn operations(config: &Config) -> Result<BTreeMap<String, String>> {
    let mut ops = BTreeMap::new();
    for (key, value) in [
        ("hide_mounts", config.settings.hide_mounts),
        ("logging", config.settings.logging),
        ("avc_spoof", config.settings.avc_spoof),
    ] {
        if let Some(value) = value {
            ops.insert(key.to_owned(), value.to_string());
        }
    }
    if let Some(value) = &config.settings.uname {
        ops.insert("uname".to_owned(), serde_json::to_string(value)?);
    }
    if let Some(value) = &config.settings.cmdline {
        ops.insert("cmdline".to_owned(), value.clone());
    }
    if let Some(value) = &config.settings.priority_uid_filter {
        ops.insert(
            "priority_uid_filter".to_owned(),
            serde_json::to_string(value)?,
        );
    }
    for rule in &config.rules {
        let (kind, path) = match rule {
            Rule::Path { path, .. } => ("path", path),
            Rule::Map { path } => ("map", path),
            Rule::Redirect { path, .. } => ("redirect", path),
            Rule::Kstat { path, .. } => ("kstat", path),
            Rule::StaticKstat { path, .. } => ("static_kstat", path),
        };
        ops.insert(format!("{kind}:{path}"), serde_json::to_string(rule)?);
    }
    for name in &config.lkm.hidden_modules {
        ops.insert(format!("module:{name}"), name.clone());
    }
    for path in &config.lkm.mount_prefixes {
        ops.insert(format!("prefix:{path}"), path.clone());
    }
    Ok(ops)
}

fn require(detection: &Detection, feature: &str) -> Result<()> {
    if !detection.supports(feature) {
        bail!("Capability unavailable: {feature}");
    }
    Ok(())
}

fn proc_write(detection: &Detection, node: &str, command: &str) -> Result<()> {
    if !detection.proc(node) {
        bail!("Capability unavailable: SUSFS proc control {node}");
    }
    let mut file = super::open_proc_control(node)?;
    // One write: proc handlers parse a complete command. Never shell-evaluate rule input.
    let bytes = format!("{command}\n");
    if file.write(bytes.as_bytes())? != bytes.len() {
        bail!("Short SUSFS proc write");
    }
    Ok(())
}

// An unavailable enable is a failed write; an unavailable disable is skipped.
fn unavailable(enabled: bool, detail: String) -> Result<Outcome> {
    if enabled {
        bail!("{detail}; the peer may use a different payload layout");
    }
    Ok(Outcome::Skipped(detail))
}

fn toggle_command(command: u32, enabled: bool, unavailable_detail: &str) -> Result<Outcome> {
    let mut payload = abi::Toggle { enabled, err: 126 };
    abi::call(command, &mut payload);
    match payload.err {
        0 => Ok(Outcome::Applied),
        126 => unavailable(enabled, unavailable_detail.to_owned()),
        err => abi::checked(err).map(|()| Outcome::Applied),
    }
}

fn toggle(detection: &Detection, capability: &str, command: u32, enabled: bool) -> Result<Outcome> {
    if !detection.supports(capability) {
        return unavailable(enabled, format!("Capability unavailable: {capability}"));
    }
    toggle_command(
        command,
        enabled,
        &format!("Capability unavailable: {capability}"),
    )
}

fn setting(config: &Config, detection: &Detection, key: &str) -> Result<Outcome> {
    match key {
        "hide_mounts" => toggle(
            detection,
            "CONFIG_KSU_SUSFS_SUS_MOUNT",
            0x0005_5561,
            config.settings.hide_mounts.unwrap_or(false),
        ),
        "logging" => toggle(
            detection,
            "CONFIG_KSU_SUSFS_ENABLE_LOG",
            0x0005_55a0,
            config.settings.logging.unwrap_or(false),
        ),
        "avc_spoof" => {
            let enabled = config.settings.avc_spoof == Some(true);
            if detection.proc("susfs_avc_spoof") {
                proc_write(
                    detection,
                    "susfs_avc_spoof",
                    if enabled { "1" } else { "0" },
                )
                .map(|()| Outcome::Applied)
            } else {
                toggle_command(
                    0x0006_0010,
                    enabled,
                    "Capability unavailable: SUSFS AVC log spoofing",
                )
            }
        }
        "uname" => {
            require(detection, "CONFIG_KSU_SUSFS_SPOOF_UNAME")?;
            let value = config
                .settings
                .uname
                .as_ref()
                .ok_or_else(|| anyhow::anyhow!("Missing uname"))?;
            let mut payload = abi::Uname {
                release: abi::bytes(&value.release)?,
                version: abi::bytes(&value.version)?,
                err: 126,
            };
            abi::call(0x0005_5590, &mut payload);
            abi::checked(payload.err).map(|()| Outcome::Applied)
        }
        "cmdline" => {
            require(detection, "CONFIG_KSU_SUSFS_SPOOF_CMDLINE_OR_BOOTCONFIG")?;
            let mut payload = abi::Text::<8192> {
                text: abi::bytes(config.settings.cmdline.as_deref().unwrap_or_default())?,
                err: 126,
            };
            abi::call(0x0005_55b0, &mut payload);
            abi::checked(payload.err).map(|()| Outcome::Applied)
        }
        "priority_uid_filter" => {
            require(detection, "CONFIG_KSU_SUSFS_PRIORITY_UID_FILTER")?;
            let packages = config
                .settings
                .priority_uid_filter
                .as_ref()
                .ok_or_else(|| anyhow::anyhow!("Missing priority UID filter"))?;
            let list = if packages.is_empty() {
                ",".to_owned()
            } else {
                packages.join(",")
            };
            let mut payload = Box::<abi::Text<65535>>::new_uninit();
            let mut payload = unsafe {
                std::ptr::write_bytes(
                    payload.as_mut_ptr().cast::<u8>(),
                    0,
                    std::mem::size_of::<abi::Text<65535>>(),
                );
                payload.assume_init()
            };
            payload.err = 126;
            payload.text[..list.len()].copy_from_slice(list.as_bytes());
            abi::call(0x0006_0030, payload.as_mut());
            abi::checked(payload.err).map(|()| Outcome::Applied)
        }
        _ if key.starts_with("module:") => proc_write(
            detection,
            "susfs_hide_modules",
            &format!("add {}", &key[7..]),
        )
        .map(|()| Outcome::Applied),
        _ if key.starts_with("prefix:") => proc_write(
            detection,
            "susfs_hide_mounts",
            &format!("add {}", &key[7..]),
        )
        .map(|()| Outcome::Applied),
        _ => bail!("Unknown SUSFS operation"),
    }
}

#[derive(Debug, PartialEq, Eq)]
enum KstatControl {
    Supercall { command: u32, clone_flags: bool },
    CloneProc,
}

fn kstat_control(detection: &Detection, full_clone: bool, update: bool) -> Result<KstatControl> {
    require(detection, "CONFIG_KSU_SUSFS_SUS_KSTAT")?;
    if full_clone && !detection.full_clone() {
        bail!("Capability unavailable: SUSFS kstat full clone");
    }
    let clone_in_add = full_clone && detection.kstat_add_accepts_clone_flags();
    if update && full_clone && !clone_in_add {
        return Ok(KstatControl::CloneProc);
    }
    Ok(KstatControl::Supercall {
        command: if update { 0x0005_5571 } else { 0x0005_5570 },
        clone_flags: clone_in_add && !update,
    })
}

fn kstat(path: &str, full_clone: bool, detection: &Detection, update: bool) -> Result<()> {
    match kstat_control(detection, full_clone, update)? {
        KstatControl::CloneProc => proc_write(
            detection,
            "susfs_kstat",
            &format!("update_sus_kstat_full_clone {path}"),
        ),
        KstatControl::Supercall {
            command,
            clone_flags,
        } => {
            let mut payload = dynamic_kstat_payload(path, clone_flags)?;
            abi::call(command, &mut payload);
            abi::checked(payload.err)
        }
    }
}

fn dynamic_kstat_payload(path: &str, clone_flags: bool) -> Result<abi::Kstat> {
    let md = fs::metadata(path)?;
    Ok(abi::Kstat {
        path: abi::bytes(path)?,
        target_ino: md.ino() as libc::c_ulong,
        ino: md.ino() as libc::c_ulong,
        dev: md.dev() as libc::c_ulong,
        nlink: md.nlink() as u32,
        size: md.size() as i64,
        atime_sec: md.atime() as libc::c_long,
        atime_nsec: md.atime_nsec() as libc::c_ulong,
        mtime_sec: md.mtime() as libc::c_long,
        mtime_nsec: md.mtime_nsec() as libc::c_ulong,
        ctime_sec: md.ctime() as libc::c_long,
        ctime_nsec: md.ctime_nsec() as libc::c_ulong,
        blocks: md.blocks() as i64,
        blksize: md.blksize() as libc::c_long,
        flags: if clone_flags { 0x0fff } else { 0x0ff3 },
        ..abi::Kstat::default()
    })
}

fn rule(rule: &Rule, detection: &Detection) -> Result<()> {
    match rule {
        Rule::Path { path, .. } | Rule::Map { path } => {
            let (feature, command) = match rule {
                Rule::Path { looping: true, .. } => ("CONFIG_KSU_SUSFS_SUS_PATH", 0x0005_5553),
                Rule::Path { .. } => ("CONFIG_KSU_SUSFS_SUS_PATH", 0x0005_5550),
                _ => ("CONFIG_KSU_SUSFS_SUS_MAP", 0x0006_0020),
            };
            require(detection, feature)?;
            let mut payload = abi::Text::<256> {
                text: abi::bytes(path)?,
                err: 126,
            };
            abi::call(command, &mut payload);
            abi::checked(payload.err)
        }
        Rule::Redirect {
            path,
            destination,
            uid_scheme,
        } => {
            if !detection.redirect_uid_schemes().contains(uid_scheme) {
                bail!("Capability unavailable: SUSFS redirect UID scheme {uid_scheme}");
            }
            let mut payload = abi::Redirect {
                target: abi::bytes(path)?,
                destination: abi::bytes(destination)?,
                uid_scheme: *uid_scheme as i32,
                err: 126,
            };
            abi::call(0x0005_55c0, &mut payload);
            abi::checked(payload.err)
        }
        Rule::Kstat { .. } => bail!("Kstat requires paired pre/post mount stages"),
        Rule::StaticKstat { path, fields } => {
            if !abi::static_kstat_profile(detection) {
                bail!("Static kstat provider is not verified or its control is unavailable");
            }
            let metadata = fs::metadata(path)?;
            let mut payload = abi::static_kstat_payload(path, fields, &metadata)?;
            abi::call_checked(0x0005_5572, &mut payload)?;
            abi::checked(payload.err)
        }
    }
}

pub fn apply(config: &Config, detection: &Detection, phase: Stage) -> Result<Report> {
    store::read_ownership()?.require_builtin()?;
    config.validate()?;
    if super::safe_mode() {
        bail!("SUSFS apply is disabled in safe mode");
    }
    if detection.status != "compatible" {
        bail!("SUSFS is unavailable or protocol is read-only");
    }
    #[cfg(target_os = "android")]
    crate::utils::switch_mnt_ns(1).context("Enter PID 1 mount namespace")?;
    apply_with_state(
        config,
        phase,
        store::read_state().context("Read SUSFS state")?,
        store::write_state,
        |key, value, state, report| {
            if key.starts_with("kstat:") {
                let parsed: Rule = serde_json::from_str(value)?;
                let Rule::Kstat { path, full_clone } = parsed else {
                    bail!("Invalid kstat rule");
                };
                apply_kstat(key, &path, full_clone, detection, phase, state, report).map(
                    |applied| {
                        if applied {
                            Outcome::Applied
                        } else {
                            Outcome::Deferred
                        }
                    },
                )
            } else if key.starts_with("path:")
                || key.starts_with("map:")
                || key.starts_with("redirect:")
                || key.starts_with("static_kstat:")
            {
                rule(&serde_json::from_str(value)?, detection).map(|()| Outcome::Applied)
            } else {
                setting(config, detection, key)
            }
        },
    )
}

fn apply_with_state(
    config: &Config,
    phase: Stage,
    mut state: State,
    mut persist: impl FnMut(&State) -> Result<()>,
    mut execute: impl FnMut(&str, &str, &mut State, &mut Report) -> Result<Outcome>,
) -> Result<Report> {
    let desired = operations(config)?;
    let mut report = Report {
        status: "saved",
        applied: Vec::new(),
        failures: BTreeMap::new(),
        skipped: BTreeMap::new(),
        deferred: Vec::new(),
        pending_reboot: Vec::new(),
    };
    state.failures.retain(|key, _| desired.contains_key(key));
    state
        .skipped
        .retain(|key, skipped| desired.get(key) == Some(&skipped.value));
    state
        .applied
        .retain(|key, _| key != "priority_uid_filter" || desired.contains_key(key));
    for key in state
        .applied
        .keys()
        .filter(|key| !desired.contains_key(*key))
    {
        report.pending_reboot.push(key.clone());
    }
    for (key, value) in &desired {
        if state.uncertain.contains_key(key) {
            continue;
        }
        let other_kstat = key
            .strip_prefix("kstat:")
            .map(|path| format!("static_kstat:{path}"))
            .or_else(|| {
                key.strip_prefix("static_kstat:")
                    .map(|path| format!("kstat:{path}"))
            });
        if other_kstat.as_ref().is_some_and(|other| {
            state.applied.contains_key(other)
                || state.snapshots.contains_key(other)
                || state.uncertain.contains_key(other)
                || state.kstat_pending.contains(other)
        }) {
            report.pending_reboot.push(key.clone());
            continue;
        }
        if state.applied.get(key) == Some(value) {
            continue;
        }
        if state.applied.contains_key(key) && key.contains(':') {
            report.pending_reboot.push(key.clone());
            continue;
        }
        if state
            .snapshots
            .get(key)
            .is_some_and(|snapshot| snapshot != value)
        {
            report.pending_reboot.push(key.clone());
            continue;
        }
        if state
            .skipped
            .get(key)
            .is_some_and(|skipped| skipped.value == *value)
        {
            continue;
        }
        if !key.starts_with("kstat:")
            && matches!(
                phase,
                Stage::PreMount | Stage::LatePreMount | Stage::PostMount
            )
        {
            continue;
        }
        state.uncertain.insert(key.clone(), value.clone());
        if let Err(error) = persist(&state) {
            state.uncertain.remove(key);
            return Err(error).context("Persist SUSFS write-ahead state");
        }
        let result = execute(key, value, &mut state, &mut report);
        match result {
            Ok(Outcome::Applied) => {
                state.uncertain.remove(key);
                state.applied.insert(key.clone(), value.clone());
                state.failures.remove(key);
                state.skipped.remove(key);
                report.applied.push(key.clone());
            }
            Ok(Outcome::Deferred) => {
                state.uncertain.remove(key);
            }
            Ok(Outcome::Skipped(reason)) => {
                state.uncertain.remove(key);
                state.failures.remove(key);
                state.skipped.insert(
                    key.clone(),
                    store::SkippedControl {
                        value: value.clone(),
                        reason,
                    },
                );
            }
            Err(error) => {
                state.uncertain.remove(key);
                state.skipped.remove(key);
                state.failures.insert(key.clone(), error.to_string());
            }
        }
        // Persist after each successful mutation: replay does not silently duplicate rules.
        persist(&state).context("Persist SUSFS operation result")?;
    }
    report.failures.clone_from(&state.failures);
    for key in state.uncertain.keys() {
        report.failures.insert(
            key.clone(),
            "Previous operation result is unknown; reboot and verify the provider before retrying"
                .to_owned(),
        );
    }
    report.skipped = state
        .skipped
        .iter()
        .map(|(key, skipped)| (key.clone(), skipped.reason.clone()))
        .collect();
    state.pending_reboot.clone_from(&report.pending_reboot);
    report.status = if !report.failures.is_empty() {
        if desired.iter().any(|(key, value)| {
            !state.failures.contains_key(key)
                && !state.uncertain.contains_key(key)
                && state.applied.get(key) == Some(value)
        }) {
            "partial"
        } else {
            "failed"
        }
    } else if !report.pending_reboot.is_empty() {
        "pending_reboot"
    } else {
        store::summarize(&state, &desired, false)
    };
    persist(&state).context("Persist SUSFS summary")?;
    Ok(report)
}

fn apply_kstat(
    key: &str,
    path: &str,
    full_clone: bool,
    detection: &Detection,
    phase: Stage,
    state: &mut State,
    report: &mut Report,
) -> Result<bool> {
    #[cfg(target_os = "android")]
    let late = crate::ksucalls::is_late_load();
    #[cfg(not(target_os = "android"))]
    let late = false;
    let captured = state.kstat_pending.iter().any(|k| k == key);
    if phase == Stage::LatePreMount && captured {
        return Ok(false);
    }
    if kstat_phase(phase, captured, late) == Some(false) {
        kstat(path, full_clone, detection, false)?;
        state.snapshots.insert(
            key.to_owned(),
            serde_json::to_string(&Rule::Kstat {
                path: path.to_owned(),
                full_clone,
            })?,
        );
        state.kstat_pending.push(key.to_owned());
        Ok(false)
    } else if kstat_phase(phase, captured, late) == Some(true) {
        kstat(path, full_clone, detection, true)?;
        state.kstat_pending.retain(|k| k != key);
        Ok(true)
    } else {
        report.pending_reboot.push(key.to_owned());
        Ok(false)
    }
}

// Some(false): capture original; Some(true): retarget; None: cannot safely apply.
const fn kstat_phase(phase: Stage, captured: bool, late: bool) -> Option<bool> {
    match (phase, captured, late) {
        (Stage::PreMount | Stage::LatePreMount, false, false) => Some(false),
        (Stage::PostMount, true, false) => Some(true),
        _ => None,
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::cell::RefCell;

    #[test]
    fn saved_full_clone_uses_the_gki_boot_pair_without_proc() {
        let reply = |text: &str| (0, Some(text.to_owned()));
        for version in ["v2.3.0", "v2.4.0"] {
            let gki = super::super::classify(
                &reply(version),
                &reply("CONFIG_KSU_SUSFS_SUS_KSTAT"),
                &reply("GKI"),
            );
            assert!(gki.proc_nodes.is_empty());
            assert_eq!(
                kstat_control(&gki, true, false).unwrap(),
                KstatControl::Supercall {
                    command: 0x0005_5570,
                    clone_flags: true,
                }
            );
            assert_eq!(
                kstat_control(&gki, true, true).unwrap(),
                KstatControl::Supercall {
                    command: 0x0005_5571,
                    clone_flags: false,
                }
            );
        }
        let mut lkm = super::super::classify(
            &reply("v2.4.0"),
            &reply("SUSFS_LKM_MODULES\nCONFIG_KSU_SUSFS_SUS_KSTAT"),
            &reply("GKI-LKM"),
        );
        assert!(kstat_control(&lkm, true, false).is_err());
        assert_eq!(
            kstat_control(&lkm, false, true).unwrap(),
            KstatControl::Supercall {
                command: 0x0005_5571,
                clone_flags: false,
            }
        );
        lkm.proc_nodes.push("susfs_kstat".to_owned());
        assert_eq!(
            kstat_control(&lkm, true, true).unwrap(),
            KstatControl::CloneProc
        );
    }

    #[test]
    fn full_clone_add_payload_includes_size_and_link_count() {
        let file = tempfile::NamedTempFile::new().unwrap();
        file.as_file().set_len(42).unwrap();
        let path = file.path().to_str().unwrap();
        let normal = dynamic_kstat_payload(path, false).unwrap();
        let clone = dynamic_kstat_payload(path, true).unwrap();
        assert_eq!(normal.flags, 0x0ff3);
        assert_eq!(clone.flags, 0x0fff);
        assert_eq!(clone.size, 42);
        assert_eq!(clone.nlink, 1);
    }

    #[test]
    fn priority_filter_unmanaged_and_empty_are_distinct() {
        let mut config = Config::default();
        assert!(
            !operations(&config)
                .unwrap()
                .contains_key("priority_uid_filter")
        );
        config.settings.priority_uid_filter = Some(Vec::new());
        assert_eq!(operations(&config).unwrap()["priority_uid_filter"], "[]");
    }

    #[test]
    fn changing_kstat_kind_requires_reboot_before_writing() {
        let mut config = Config {
            schema: 2,
            ..Config::default()
        };
        config.rules.push(Rule::StaticKstat {
            path: "/data/test".to_owned(),
            fields: super::super::model::StaticKstat {
                size: Some(1),
                ..Default::default()
            },
        });
        let mut state = State::default();
        state
            .snapshots
            .insert("kstat:/data/test".to_owned(), "old".to_owned());
        let report = apply_with_state(
            &config,
            Stage::Live,
            state,
            |_| Ok(()),
            |_, _, _, _| panic!("must not replace an existing kstat rule"),
        )
        .unwrap();
        assert_eq!(report.status, "pending_reboot");
        assert_eq!(report.pending_reboot, ["static_kstat:/data/test"]);
    }

    #[test]
    fn uncertain_operation_is_not_replayed() {
        let mut config = Config {
            schema: 2,
            ..Config::default()
        };
        config.rules.push(Rule::StaticKstat {
            path: "/data/test".to_owned(),
            fields: super::super::model::StaticKstat {
                size: Some(1),
                ..Default::default()
            },
        });
        let mut state = State::default();
        state
            .uncertain
            .insert("static_kstat:/data/test".to_owned(), "prior".to_owned());
        let saved = RefCell::new(State::default());
        let report = apply_with_state(
            &config,
            Stage::Live,
            state,
            |state| {
                *saved.borrow_mut() = state.clone();
                Ok(())
            },
            |_, _, _, _| panic!("uncertain operations must not be replayed"),
        )
        .unwrap();
        assert_eq!(report.status, "failed");
        assert!(report.failures.contains_key("static_kstat:/data/test"));
        assert!(
            saved
                .borrow()
                .uncertain
                .contains_key("static_kstat:/data/test")
        );
    }

    #[test]
    fn boot_stages_only_mark_attempted_operations_uncertain_and_retry_failures() {
        let mut config = Config::default();
        config.settings.logging = Some(true);
        config.rules.push(Rule::Kstat {
            path: "/data/test".to_owned(),
            full_clone: false,
        });
        let persisted = RefCell::new(State::default());
        let snapshots = RefCell::new(Vec::new());
        let mut attempts = Vec::new();
        for phase in [
            Stage::PreMount,
            Stage::PostMount,
            Stage::PostMount,
            Stage::Deferred,
            Stage::Deferred,
        ] {
            let state = persisted.borrow().clone();
            let report = apply_with_state(
                &config,
                phase,
                state,
                |state| {
                    snapshots.borrow_mut().push(state.clone());
                    *persisted.borrow_mut() = state.clone();
                    Ok(())
                },
                |key, value, state, _| {
                    assert_eq!(
                        persisted.borrow().uncertain.get(key),
                        Some(&value.to_owned())
                    );
                    attempts.push((phase, key.to_owned()));
                    if key.starts_with("kstat:") {
                        if phase == Stage::PreMount {
                            state.kstat_pending.push(key.to_owned());
                            state.snapshots.insert(key.to_owned(), value.to_owned());
                            Ok(Outcome::Deferred)
                        } else {
                            state.kstat_pending.retain(|pending| pending != key);
                            Ok(Outcome::Applied)
                        }
                    } else if attempts.iter().filter(|(_, key)| key == "logging").count() == 1 {
                        bail!("temporary error")
                    } else {
                        Ok(Outcome::Applied)
                    }
                },
            )
            .unwrap();
            if phase == Stage::PreMount || phase == Stage::PostMount {
                assert!(!persisted.borrow().uncertain.contains_key("logging"));
                assert_ne!(report.status, "failed");
            } else if attempts.iter().filter(|(_, key)| key == "logging").count() == 1 {
                assert!(report.failures.contains_key("logging"));
            } else {
                assert!(report.failures.is_empty());
            }
        }
        assert_eq!(
            attempts
                .iter()
                .filter(|(_, key)| key.starts_with("kstat:"))
                .count(),
            2
        );
        assert_eq!(
            attempts.iter().filter(|(_, key)| key == "logging").count(),
            2
        );
        let state = persisted.borrow();
        assert!(state.failures.is_empty());
        assert!(state.uncertain.is_empty());
        assert_eq!(
            store::summarize(&state, &operations(&config).unwrap(), false),
            "applied"
        );
        assert!(
            snapshots
                .borrow()
                .iter()
                .any(|state| state.uncertain.contains_key("logging"))
        );
    }

    #[test]
    fn failed_write_ahead_persistence_prevents_execution() {
        let mut config = Config::default();
        config.settings.logging = Some(true);
        let mut executed = false;
        let result = apply_with_state(
            &config,
            Stage::Deferred,
            State::default(),
            |_| bail!("storage unavailable"),
            |_, _, _, _| {
                executed = true;
                Ok(Outcome::Applied)
            },
        );
        assert!(result.is_err());
        assert!(!executed);
    }

    #[test]
    fn deferred_stage_does_not_erase_existing_uncertainty() {
        let mut config = Config::default();
        config.settings.logging = Some(true);
        let mut state = State::default();
        state
            .uncertain
            .insert("logging".to_owned(), "true".to_owned());
        let saved = RefCell::new(State::default());
        let report = apply_with_state(
            &config,
            Stage::PreMount,
            state,
            |state| {
                *saved.borrow_mut() = state.clone();
                Ok(())
            },
            |_, _, _, _| panic!("deferred operation must not run"),
        )
        .unwrap();
        assert_eq!(report.status, "failed");
        assert!(saved.borrow().uncertain.contains_key("logging"));
    }

    #[test]
    fn dynamic_kstat_requires_the_real_pre_post_pair() {
        assert_eq!(kstat_phase(Stage::PreMount, false, false), Some(false));
        assert_eq!(kstat_phase(Stage::LatePreMount, false, false), Some(false));
        assert_eq!(kstat_phase(Stage::PostMount, true, false), Some(true));
        assert_eq!(kstat_phase(Stage::PostMount, false, false), None);
        assert_eq!(kstat_phase(Stage::PreMount, true, false), None);
        for phase in [Stage::Live, Stage::Deferred] {
            assert_eq!(kstat_phase(phase, false, false), None);
            assert_eq!(kstat_phase(phase, true, false), None);
        }
        for phase in [
            Stage::PreMount,
            Stage::LatePreMount,
            Stage::PostMount,
            Stage::Deferred,
            Stage::Live,
        ] {
            assert_eq!(kstat_phase(phase, false, true), None);
            assert_eq!(kstat_phase(phase, true, true), None);
        }
    }

    #[test]
    fn late_pre_mount_captures_missing_rules_once() {
        let mut config = Config::default();
        config.rules.push(Rule::Kstat {
            path: "/data/test".to_owned(),
            full_clone: false,
        });
        let persisted = RefCell::new(State::default());
        for _ in 0..2 {
            let state = persisted.borrow().clone();
            let report = apply_with_state(
                &config,
                Stage::LatePreMount,
                state,
                |state| {
                    *persisted.borrow_mut() = state.clone();
                    Ok(())
                },
                |key, value, state, _| {
                    if !state.kstat_pending.iter().any(|pending| pending == key) {
                        state.kstat_pending.push(key.to_owned());
                        state.snapshots.insert(key.to_owned(), value.to_owned());
                    }
                    Ok(Outcome::Deferred)
                },
            )
            .unwrap();
            assert!(report.pending_reboot.is_empty());
        }
        assert_eq!(
            persisted.borrow().kstat_pending,
            ["kstat:/data/test".to_owned()]
        );
    }

    #[test]
    fn extension_controls_require_a_compatible_protocol_and_proc_node() {
        let mut detection = Detection {
            status: "compatible",
            version: "v2.3.0".to_owned(),
            variant: "GKI".to_owned(),
            implementation: "builtin",
            audited: true,
            features: vec!["CONFIG_KSU_SUSFS_SUS_KSTAT".to_owned()],
            proc_nodes: vec!["susfs_kstat".to_owned()],
        };
        assert!(detection.proc("susfs_kstat"));
        assert!(!detection.proc("susfs_avc_spoof"));
        detection.status = "unknown_protocol";
        assert!(!detection.proc("susfs_kstat"));
        assert!(!detection.supports("CONFIG_KSU_SUSFS_SUS_KSTAT"));
    }

    #[test]
    fn redirect_rejects_unavailable_schemes_before_writing() {
        let mut detection = super::super::classify(
            &(0, Some("v2.4.0".into())),
            &(0, Some("CONFIG_KSU_SUSFS_SUS_PATH".into())),
            &(0, Some("GKI".into())),
        );
        let redirect = |uid_scheme| Rule::Redirect {
            path: "/source".into(),
            destination: "/destination".into(),
            uid_scheme,
        };
        assert!(
            rule(&redirect(4), &detection)
                .unwrap_err()
                .to_string()
                .contains("UID scheme 4")
        );
        detection
            .features
            .push("CONFIG_KSU_SUSFS_OPEN_REDIRECT".into());
        assert!(
            rule(&redirect(5), &detection)
                .unwrap_err()
                .to_string()
                .contains("UID scheme 5")
        );
    }

    #[test]
    fn apply_classifies_and_persists_failures_and_skips() {
        let mut config = Config::default();
        config.settings.logging = Some(true);
        config.settings.hide_mounts = Some(true);
        let persisted = RefCell::new(State::default());
        let report = apply_with_state(
            &config,
            Stage::Deferred,
            State::default(),
            |state| {
                *persisted.borrow_mut() = state.clone();
                Ok(())
            },
            |key, _, _, _| match key {
                "logging" => {
                    bail!("SUSFS returned error -22; the peer may use a different payload layout")
                }
                "hide_mounts" => Ok(Outcome::Skipped(
                    "Capability unavailable: CONFIG_KSU_SUSFS_SUS_MOUNT".to_owned(),
                )),
                _ => Ok(Outcome::Applied),
            },
        )
        .unwrap();
        assert_eq!(report.status, "failed");
        assert!(report.failures["logging"].contains("payload layout"));
        assert!(report.skipped.contains_key("hide_mounts"));
        let state = persisted.borrow();
        assert!(state.failures.contains_key("logging"));
        assert!(state.skipped.contains_key("hide_mounts"));
        assert!(state.uncertain.is_empty());
    }

    #[test]
    fn disabling_an_unavailable_control_is_skipped_not_failed() {
        assert_eq!(
            unavailable(false, "Capability unavailable".to_owned()).unwrap(),
            Outcome::Skipped("Capability unavailable".to_owned())
        );
        let error = unavailable(true, "Capability unavailable".to_owned()).unwrap_err();
        assert!(error.to_string().contains("payload layout"));
    }
}
