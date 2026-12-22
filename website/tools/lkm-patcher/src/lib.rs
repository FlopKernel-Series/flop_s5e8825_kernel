//! Injects the KernelSU LKM into a boot image ramdisk, for the browser build.
//!
//! Only the ramdisk path is implemented: `init` becomes `init.real`, `ksuinit`
//! takes its place and `kernelsu.ko` is written next to it. Backups, config
//! entries and the kernel-image injection are deliberately out of scope.

use std::cell::RefCell;
use std::io::Cursor;

use android_bootimg::cpio::{Cpio, CpioEntry};
use android_bootimg::parser::{BootImage, BootImageVersion, RamdiskImage};
use android_bootimg::patcher::BootImagePatchOption;
use anyhow::{anyhow, ensure, Context, Result};
use regex_lite::Regex;

thread_local! {
    static RESULT: RefCell<Vec<u8>> = const { RefCell::new(Vec::new()) };
    static ERROR: RefCell<Vec<u8>> = const { RefCell::new(Vec::new()) };
}

/// KMIs whose ABI broke within one Android release, so they ship per generation.
const KMI_GENERATIONS: &[(&str, &[u32])] = &[("android17-6.18", &[5, 6])];

fn format_kmi(android_version: &str, kernel_version: &str, generation: Option<u32>) -> String {
    let kmi = format!("{android_version}-{kernel_version}");
    let Some((_, generations)) = KMI_GENERATIONS.iter().find(|(name, _)| *name == kmi) else {
        return kmi;
    };
    let chosen = generation
        .and_then(|current| generations.iter().rev().find(|g| **g <= current))
        .or_else(|| match generation {
            Some(_) => generations.first(),
            None => generations.last(),
        });
    match chosen {
        Some(g) => format!("{kmi}-kg{g}"),
        None => kmi,
    }
}

fn parse_kmi(buffer: &[u8]) -> Result<String> {
    let re = Regex::new(r"(\d+\.\d+)(?:\S+)?(android\d+)(?:-(\d+))?").context("compile regex")?;
    buffer
        .windows(4)
        .enumerate()
        .filter(|(_, x)| {
            x[1] == b'.'
                && x[2].is_ascii_digit()
                && match x[0] {
                    b'5' => x[3].is_ascii_digit(),
                    b'6'..=b'9' => true,
                    _ => false,
                }
        })
        .find_map(|(i, _)| {
            let candidate = &buffer[i..buffer.len().min(i + 100)];
            let end = candidate
                .iter()
                .position(|c| *c == 0)
                .unwrap_or(candidate.len());
            let text = std::str::from_utf8(&candidate[..end]).ok()?;
            let caps = re.captures(text)?;
            let generation = caps.get(3).and_then(|m| m.as_str().parse().ok());
            Some(format_kmi(
                caps.get(2)?.as_str(),
                caps.get(1)?.as_str(),
                generation,
            ))
        })
        .ok_or_else(|| anyhow!("kmi_not_found"))
}

/// For vendor boot, prefer the `init_boot` ramdisk entry over the empty-named one.
fn extract_ramdisk(ramdisk_image: &RamdiskImage) -> Result<(Cpio, Option<usize>)> {
    if ramdisk_image.is_vendor_ramdisk() {
        let (index, entry) = ramdisk_image
            .iter_vendor_ramdisk()
            .enumerate()
            .find(|(_, entry)| entry.get_name_raw() == b"init_boot")
            .or_else(|| {
                ramdisk_image
                    .iter_vendor_ramdisk()
                    .enumerate()
                    .find(|(_, entry)| entry.get_name_raw().is_empty())
            })
            .ok_or_else(|| anyhow!("missing_vendor_ramdisk_entry"))?;
        let mut data = Vec::new();
        entry.dump(&mut data, false)?;
        Ok((Cpio::load_from_data(&data)?, Some(index)))
    } else {
        let mut data = Vec::new();
        ramdisk_image.dump(&mut data, false)?;
        Ok((Cpio::load_from_data(&data)?, None))
    }
}

fn patch(image: &[u8], module: &[u8], init: &[u8]) -> Result<Vec<u8>> {
    let boot_image = BootImage::parse(image).context("parse_boot_image")?;
    if let BootImageVersion::Android(version) = boot_image.get_header().get_version() {
        ensure!(version >= 3, "bootimage_version_{version}_unsupported");
    }

    let (mut cpio, vendor_ramdisk) = match boot_image.get_blocks().get_ramdisk() {
        Some(ramdisk) => extract_ramdisk(ramdisk)?,
        None => (Cpio::new(), None),
    };
    ensure!(!cpio.is_magisk_patched(), "magisk_patched");

    if !cpio.exists("kernelsu.ko") && cpio.exists("init") {
        cpio.mv("init", "init.real")?;
    }
    cpio.add("init", CpioEntry::regular(0o755, Box::new(init.to_vec())))?;
    cpio.add(
        "kernelsu.ko",
        CpioEntry::regular(0o755, Box::new(module.to_vec())),
    )?;

    let mut ramdisk = Vec::new();
    cpio.dump(&mut ramdisk)?;

    let mut patcher = BootImagePatchOption::new(&boot_image);
    if let Some(index) = vendor_ramdisk {
        patcher.replace_vendor_ramdisk(index, Box::new(Cursor::new(ramdisk)), false);
    } else {
        patcher.replace_ramdisk(Box::new(Cursor::new(ramdisk)), false);
    }

    let mut output = Cursor::new(Vec::with_capacity(image.len() + module.len() + init.len()));
    patcher.patch(&mut output)?;
    Ok(output.into_inner())
}

fn detect(image: &[u8]) -> Result<String> {
    let boot_image = BootImage::parse(image).context("parse_boot_image")?;
    let kernel = boot_image
        .get_blocks()
        .get_kernel()
        .ok_or_else(|| anyhow!("no_kernel_in_image"))?;
    let mut raw = Vec::new();
    kernel.dump(&mut raw, false)?;
    parse_kmi(&raw)
}

fn store(result: Result<Vec<u8>>) -> u32 {
    match result {
        Ok(value) => {
            RESULT.with(|slot| *slot.borrow_mut() = value);
            ERROR.with(|slot| slot.borrow_mut().clear());
            1
        }
        Err(error) => {
            ERROR.with(|slot| *slot.borrow_mut() = format!("{error:#}").into_bytes());
            0
        }
    }
}

#[cfg(target_arch = "wasm32")]
mod exports {
    use std::alloc::{alloc as allocate, dealloc, Layout};

    use super::{detect, patch, store, ERROR, RESULT};

    fn layout(size: usize) -> Layout {
        // SAFETY: align is 1, so the layout is always valid.
        unsafe { Layout::from_size_align_unchecked(size.max(1), 1) }
    }

    /// Copies the caller buffer in and frees it.
    unsafe fn take(pointer: *mut u8, length: usize) -> Vec<u8> {
        let bytes = std::slice::from_raw_parts(pointer, length).to_vec();
        dealloc(pointer, layout(length));
        bytes
    }

    #[no_mangle]
    pub extern "C" fn alloc(size: usize) -> *mut u8 {
        // SAFETY: align is 1, so the layout is always valid.
        unsafe { allocate(layout(size)) }
    }

    #[no_mangle]
    pub extern "C" fn result_ptr() -> *const u8 {
        RESULT.with(|slot| slot.borrow().as_ptr())
    }

    #[no_mangle]
    pub extern "C" fn result_len() -> usize {
        RESULT.with(|slot| slot.borrow().len())
    }

    #[no_mangle]
    pub extern "C" fn error_ptr() -> *const u8 {
        ERROR.with(|slot| slot.borrow().as_ptr())
    }

    #[no_mangle]
    pub extern "C" fn error_len() -> usize {
        ERROR.with(|slot| slot.borrow().len())
    }

    #[no_mangle]
    pub unsafe extern "C" fn detect_kmi(pointer: *mut u8, length: usize) -> u32 {
        let image = take(pointer, length);
        store(detect(&image).map(String::into_bytes))
    }

    #[no_mangle]
    pub unsafe extern "C" fn patch_lkm(
        image_pointer: *mut u8,
        image_length: usize,
        module_pointer: *mut u8,
        module_length: usize,
        init_pointer: *mut u8,
        init_length: usize,
    ) -> u32 {
        let image = take(image_pointer, image_length);
        let module = take(module_pointer, module_length);
        let init = take(init_pointer, init_length);
        store(patch(&image, &module, &init))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn env_path(name: &str) -> Option<std::path::PathBuf> {
        std::env::var_os(name).map(std::path::PathBuf::from)
    }

    #[test]
    fn kmi_generation_selects_newest_not_exceeding() {
        assert_eq!(format_kmi("android17", "6.18", Some(5)), "android17-6.18-kg5");
        assert_eq!(format_kmi("android17", "6.18", Some(6)), "android17-6.18-kg6");
        assert_eq!(format_kmi("android17", "6.18", Some(7)), "android17-6.18-kg6");
        assert_eq!(format_kmi("android14", "6.1", None), "android14-6.1");
    }

    #[test]
    fn detects_kmi_from_a_kernel_image() {
        let Some(image) = env_path("LKM_TEST_BOOT") else {
            eprintln!("skipping: LKM_TEST_BOOT is unset");
            return;
        };
        let image = std::fs::read(image).unwrap();
        let kmi = detect(&image).expect("detect kmi");
        assert!(kmi.starts_with("android"), "unexpected kmi {kmi}");
    }

    #[test]
    fn patches_a_real_ramdisk_image() {
        let Some(image) = env_path("LKM_TEST_IMAGE") else {
            eprintln!("skipping: LKM_TEST_IMAGE is unset");
            return;
        };
        let Some(module) = env_path("LKM_TEST_MODULE") else {
            eprintln!("skipping: LKM_TEST_MODULE is unset");
            return;
        };
        let Some(init) = env_path("LKM_TEST_KSUINIT") else {
            eprintln!("skipping: LKM_TEST_KSUINIT is unset");
            return;
        };

        let image = std::fs::read(image).unwrap();
        let module = std::fs::read(module).unwrap();
        let init = std::fs::read(init).unwrap();

        let output = patch(&image, &module, &init).expect("patch");
        let patched = BootImage::parse(&output).expect("reparse");
        let ramdisk = patched.get_blocks().get_ramdisk().expect("ramdisk");
        let (cpio, _) = extract_ramdisk(ramdisk).expect("cpio");
        assert!(cpio.exists("kernelsu.ko"), "module missing");
        assert!(cpio.exists("init.real"), "original init was not kept");
        assert_eq!(
            cpio.entry_by_name("kernelsu.ko")
                .and_then(CpioEntry::data)
                .map(<[u8]>::to_vec),
            Some(module),
            "module bytes differ"
        );
    }
}
