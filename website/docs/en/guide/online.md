---
title: Online Patching
description: Patch a boot image in the browser, nothing is uploaded, the result downloads straight away
createTime: 2026/12/14 00:00:00
permalink: /en/guide/online/
copyright:
  creation: original
  license: CC-BY-4.0
  author:
    name: LyraVoid
---

# Online Patching

<Badge text="Runs in the browser" type="info" /> <Badge text="Needs fastboot" type="warning" />

Drop a stock `boot` / `init_boot` / `vendor_boot` image into the card below. The patch runs in this tab: it unpacks the ramdisk, writes `ksuinit` and the `kernelsu.ko` matching the device KMI, repacks the image and downloads the result. The image is never uploaded to a server.

`kernelsu.ko` comes from the newest GitHub release and is fetched by architecture and KMI only when patching starts, so it always matches the latest version.

Compared with pushing the image into the device and patching it with the Manager, this saves one round trip: the file is already on the computer, and so is the result.

<LkmPatcher />

## How to Use It

::: steps

1. **Drop in the stock image**

   A `boot` / `init_boot` / `vendor_boot` matching the installed system build and slot.

2. **Confirm the KMI**

   It is detected when the image carries a kernel. An `init_boot` holds only a ramdisk, so the KMI and architecture have to be chosen by hand.

3. **Download and flash the same partition**

   The result is named `patched_*`. The partition rule is the same as [LKM install](/en/guide/install/lkm/#confirm-the-partition-first): with an `init_boot` and a KMI that is not `android12-*`, flash `init_boot`; otherwise flash `boot`.

:::

```sh
fastboot flash init_boot patched_init_boot.img
```

On an A/B device, check `fastboot getvar current-slot` and write only the current slot; never `--slot all`.

::: danger A wrong partition means the device will not boot

Confirm the partition and slot, and keep the stock image at hand. Recovery steps are in [Bootloop Rescue](/en/guide/rescue-bootloop/).

:::

## Related Pages

- [LKM install](/en/guide/install/lkm/)
- [Installation Options](/en/guide/install/)
- [Bootloop Rescue](/en/guide/rescue-bootloop/)
- [FAQ](/en/guide/faq/)

*[LKM]: Loadable Kernel Module
*[KMI]: Kernel Module Interface
