## A failing make stage must abort the build: silently packaging artifacts
## from a previous run is worse than a loud failure.
run_make() {
    local echo_out=0 rc

    if [ "$1" = "-v" ]; then
        echo_out=1
        shift
    fi

    set +e
    if [ "$echo_out" = "1" ]; then
        make "$@" 2>&1 | tee -a log.txt
    else
        make "$@" 2>&1 | tee -a log.txt > /dev/null
    fi
    rc=${PIPESTATUS[0]}
    set -e
    if [ "$rc" -ne 0 ]; then
        echo -e "\n$(log_err "make failed with status $rc -- aborting before packaging")\n"
        exit 1
    fi
}

## Kbuild/modpost errors do not always surface as a non-zero exit status.
check_build_log() {
    local hits

    hits=$(grep -nE "^(ERROR:|.*modpost: .*undefined!|Error [0-9]+$)" log.txt | head -5)
    if [ -n "$hits" ]; then
        echo -e "\n$(log_err "Build log reports errors -- aborting before packaging")\n"
        echo "$hits"
        exit 1
    fi
}

build() {
    # Delete log.txt at the start
    rm -f log.txt

    # Skip Samsung FIPS/FMP build-time integrity/HMAC embedding.
    : "${SKIP_FIPS_CRYPTO_INTEGRITY:=1}"
    : "${SKIP_EXYNOS_FMP_INTEGRITY:=1}"
    export SKIP_FIPS_CRYPTO_INTEGRITY
    export SKIP_EXYNOS_FMP_INTEGRITY

    if [ "$USE_CCACHE" == "1" ]; then
        export CC="ccache clang"
    else
        export CC="clang"
    fi

    export PLATFORM_VERSION="12"
    export ANDROID_MAJOR_VERSION="s"
    export TARGET_SOC="s5e8825"

    export LLVM=1
    export LLVM_IAS=1
    export ARCH=arm64

    rm -rf "$MOD_OUTDIR" 2>/dev/null

    # Build config fragments list
    FRAGMENTS=""
    [ "$DO_KSU" = "1" ] && FRAGMENTS="$FRAGMENTS ksunext.config"
    [ "$DO_SUKI" = "1" ] && FRAGMENTS="$FRAGMENTS bakasu.config"
    [ "$DO_FINASU" = "1" ] && FRAGMENTS="$FRAGMENTS finasu.config"
    [ "$DO_NHMOD" = "1" ] && [ "$DO_REGEN" != "1" ] && FRAGMENTS="$FRAGMENTS nethunter.config"
    [ "$DROIDSPACES" = "1" ] && [ "$DO_REGEN" != "1" ] && FRAGMENTS="$FRAGMENTS droidspaces.config"
    [ "$KCFI" = "1" ] && [ "$DO_REGEN" != "1" ] && FRAGMENTS="$FRAGMENTS kcfi.config"

    if [ "$DO_QUIET" = "1" ]; then
        run_make -j$(nproc --all) O=$OUTDIR CC="$CC" "$DEFCONFIG" $FRAGMENTS
    else
        run_make -v -j$(nproc --all) O=$OUTDIR CC="$CC" "$DEFCONFIG" $FRAGMENTS
    fi

    check_build_log

    if [ "$IS_RELEASE" = "1" ]; then
        VERSION_STR="\"-Floppy-$FK_VER-$FK_TYPE_SHORT-release\""
        VERSION_NOAUTO="1"
    else
        VERSION_STR="\"-Floppy-$FK_VER-$FK_TYPE_SHORT\""
    fi

    rm -f "$OUT_KERNEL"

    if [ "$DO_REGEN" = "1" ]; then
        if [ "$DO_KSU" = "1" ] || [ "$DO_SUKI" = "1" ] || [ "$DO_FINASU" = "1" ] || [ "$DO_NHMOD" = "1" ]; then
            log_err "Can't regenerate with KSU variant or NetHunter argument"
            exit 1
        fi
        if [ "$DO_PERM" = "1" ]; then
            log_err "Can't regenerate with Permissive argument"
            exit 1
        fi
        cp -f out/.config arch/arm64/configs/$DEFCONFIG
        log_info "Configuration regenerated. Check the changes!"
        exit 0
    fi

    scripts/config --file "$KDIR/out/.config" --set-val LOCALVERSION "$VERSION_STR"

    if [ "$VERSION_NOAUTO" = "1" ]; then
        scripts/config --file "$KDIR/out/.config" --disable LOCALVERSION_AUTO
        scripts/config --file "$KDIR/out/.config" --disable MODULE_SCMVERSION
    else
        scripts/config --file "$KDIR/out/.config" --enable LOCALVERSION_AUTO
        scripts/config --file "$KDIR/out/.config" --enable MODULE_SCMVERSION
    fi

    if [ "$DO_MENUCONFIG" = "1" ]; then
        if [ "$DO_QUIET" = "1" ]; then
            make O=$OUTDIR CC="$CC" menuconfig > /dev/null 2>&1
        else
            make O=$OUTDIR CC="$CC" menuconfig 2>&1 >> log.txt
        fi
    fi

    if [ "$DO_FLTO" = "1" ]; then
        scripts/config --file "$KDIR/out/.config" --enable CONFIG_LTO_CLANG_FULL
        scripts/config --file "$KDIR/out/.config" --disable CONFIG_LTO_CLANG_THIN
    fi


    echo -e "\n$(log_info "Starting compilation...")\n"

    if [ "$DO_QUIET" = "1" ]; then
        run_make -j$(nproc --all) O=$OUTDIR CC="$CC" dtbs

        run_make -j$(nproc --all) O=$OUTDIR CC="$CC"

        run_make -j$(nproc --all) O=$OUTDIR CC="$CC" \
            INSTALL_MOD_STRIP="--strip-debug --keep-section=.ARM.attributes" \
            INSTALL_MOD_PATH="$MOD_OUTDIR" modules_install
    else
        run_make -v -j$(nproc --all) O=$OUTDIR CC="$CC" dtbs

        run_make -v -j$(nproc --all) O=$OUTDIR CC="$CC"

        run_make -v -j$(nproc --all) O=$OUTDIR CC="$CC" \
            INSTALL_MOD_STRIP="--strip-debug --keep-section=.ARM.attributes" \
            INSTALL_MOD_PATH="$MOD_OUTDIR" modules_install
    fi

    check_build_log
}
