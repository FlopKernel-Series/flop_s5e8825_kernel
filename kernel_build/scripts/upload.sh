# shellcheck shell=bash

telegram_upload_failed() {
    log_err "Telegram upload failed for ${1##*/}. $2"
    if command -v notify-send >/dev/null; then
        timeout 3s notify-send --app-name=FlopKernel "Telegram upload failed" "$2" >/dev/null 2>&1 || true
    fi
}

telegram_upload() {
    local file="$1" caption="${2:-}"
    local chat_id bot_token size md5 form_path response status error
    local attempt max_attempts=4 retry_delay=3

    if [[ ! -r ../chat_ci || ! -r ../bot_token ]] ||
       ! chat_id=$(<../chat_ci) || ! bot_token=$(<../bot_token) ||
       [[ ! "$chat_id" =~ [^[:space:]] || ! "$bot_token" =~ ^[0-9]+:[a-zA-Z0-9_-]+$ ]]; then
        telegram_upload_failed "$file" "Check ../chat_ci and ../bot_token"
        return 1
    fi
    if ! command -v curl >/dev/null || ! command -v python3 >/dev/null; then
        telegram_upload_failed "$file" "Telegram uploads require curl and python3"
        return 1
    fi
    if [[ ! -f "$file" ]] || ! size=$(stat -Lc '%s' -- "$file"); then
        telegram_upload_failed "$file" "Build ZIP is missing or inaccessible"
        return 1
    fi
    if (( size > 50 * 1024 * 1024 )); then
        telegram_upload_failed "$file" "ZIP exceeds the hosted Bot API's 50 MB upload limit"
        return 1
    fi
    if ! md5=$(md5sum < "$file"); then
        telegram_upload_failed "$file" "Could not read the build ZIP"
        return 1
    fi
    caption+="*MD5*: \`${md5%% *}\`"
    form_path=${file//\\/\\\\}
    form_path=${form_path//\"/\\\"}

    log_info "Uploading ${file##*/} to Telegram ($((size / 1024 / 1024)) MiB)"
    for ((attempt = 1; attempt <= max_attempts; attempt++)); do
        if response=$(curl --progress-bar --show-error --connect-timeout 15 \
                --speed-limit 1024 --speed-time 30 --max-time "${TELEGRAM_UPLOAD_TIMEOUT:-600}" \
                --write-out $'\n%{http_code}' --config - \
                --form-string "chat_id=$chat_id" \
                --form "document=@\"$form_path\"" \
                --form-string "parse_mode=Markdown" \
                --form-string "caption=$caption" \
                <<< "url = \"https://api.telegram.org/bot${bot_token}/sendDocument\""); then
            status=${response##*$'\n'}
            if error=$(python3 -c '
import json
import sys

status = sys.argv[1]
try:
    reply = json.load(sys.stdin)
except ValueError:
    reply = None

if isinstance(reply, dict) and status.startswith("2") and reply.get("ok") is True:
    sys.exit(0)

description = reply.get("description") if isinstance(reply, dict) else None
description = description or "unexpected Telegram response"
print(f"HTTP {status} ({description})")
sys.exit(1)
' "$status" <<< "${response%$'\n'*}"); then
                log_info "Telegram upload complete for ${file##*/}"
                return 0
            fi
            error=${error:-Could not read the Telegram response}
            case "$status" in
                408|429|5[0-9][0-9]) ;;
                *) break ;;
            esac
        else
            error="Transfer failed. See the curl error above"
        fi

        if ((attempt < max_attempts)); then
            log_warn "Telegram upload attempt $attempt/$max_attempts failed ($error)." \
                "Retrying in $retry_delay seconds"
            sleep "$retry_delay" || return 1
        fi
    done

    telegram_upload_failed "$file" "$error"
    return 1
}

upload() {
    local caption nh_caption

    cd "$KDIR" || return 1

    if [ "$DO_BASHUP" = "1" ]; then
        if [ -f "$ZIP_PATH" ]; then
            echo -e "\n$(log_info "Uploading build and log to bashupload.com")\n"
            curl -T "$ZIP_PATH" bashupload.com || log_warn "bashupload operation failed (ignored)"
            curl -T log.txt bashupload.com || log_warn "bashupload operation failed (ignored)"
        else
            log_warn "No ZIP package at $ZIP_PATH, nothing to upload to bashupload.com"
        fi
    fi

    if [ "$DO_TG" = "1" ]; then
        caption="Build info:
*Device*: \`${DEVICE} [${CODENAME}]\`
*Kernel Version*: \`${LINUX_VER}\`
*Compiler*: \`${KBUILD_COMPILER_STRING}\`
*Build host*: \`${BUILD_HOST}\`
*Commit / Branch*: [($(git rev-parse HEAD | cut -c -7))]($KERNEL_URL/commit/$(git rev-parse HEAD)) / \`$(git rev-parse --abbrev-ref HEAD)\`
*Build variant*: \`${FK_TYPE}\` / \`${BUILD_TYPE}$([ "$DO_CLEAN" -eq 1 ] && echo " (clean)" || echo " (dirty)")\`
*Timestamp*: \`${DATE}\`
"
        telegram_upload "$ZIP_PATH" "$caption" || return 1

        if [ -n "${NH_MODULE_PATH:-}" ] && [ -f "$NH_MODULE_PATH" ]; then
            printf -v nh_caption 'Nethunter Extras for %s %s (%s) @ %s\n*Build*: `%s`\n' \
                "$FK_VER" "$FK_TYPE" "$CODENAME" "$DATE" "${ZIP_PATH##*/}"
            telegram_upload "$NH_MODULE_PATH" "$nh_caption"
        fi
    fi
}
