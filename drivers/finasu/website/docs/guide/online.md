---
title: 在线修补
description: 在浏览器里修补启动镜像，镜像不上传，产物直接下载
createTime: 2026/12/14 00:00:00
permalink: /guide/online/
copyright:
  creation: original
  license: CC-BY-4.0
  author:
    name: LyraVoid
---

# 在线修补

<Badge text="浏览器内完成" type="info" /> <Badge text="需要 fastboot" type="warning" />

把原厂 `boot` / `init_boot` / `vendor_boot` 镜像拖进下面的卡片，修补就在这个标签页里完成：解包 ramdisk，写入 `ksuinit` 和与设备 KMI 匹配的 `kernelsu.ko`，重新打包后直接下载。镜像不会上传到任何服务器。

`kernelsu.ko` 取自最近一次 GitHub 发布包，开始修补时才按架构和 KMI 下载，所以与最新版本一致。

比起先把镜像推进设备、再用管理器修补，这样少一次文件往返——文件本来就在电脑上，修完也在同一个目录。

<LkmPatcher />

## 怎么用

::: steps

1. **拖入原厂镜像**

   与当前系统版本和槽位完全匹配的 `boot` / `init_boot` / `vendor_boot`。

2. **确认 KMI**

   镜像里带内核时自动识别。`init_boot` 只有 ramdisk，没有内核可读，需要自己选 KMI 与架构。

3. **下载并刷入同一分区**

   产物以 `patched_` 开头。分区判断和 [LKM 安装](/guide/install/lkm/#先确认分区) 相同：有 `init_boot` 且 KMI 不是 `android12-*` 时刷 `init_boot`，否则刷 `boot`。

:::

```sh
fastboot flash init_boot patched_init_boot.img
```

A/B 设备先 `fastboot getvar current-slot`，只写当前槽位，不要用 `--slot all`。

::: danger 刷错分区会直接无法开机

刷之前确认分区与槽位，并准备好原厂镜像。恢复步骤见[救砖](/guide/rescue-bootloop/)。

:::

## 相关页面

- [LKM 安装](/guide/install/lkm/)
- [安装与刷写概览](/guide/install/)
- [救砖](/guide/rescue-bootloop/)
- [常见问题与解答](/guide/faq/)

*[LKM]: Loadable Kernel Module，可加载内核模块
*[KMI]: Kernel Module Interface，Android 内核模块接口版本
