package me.weishu.kernelsu.ui.coui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.itos.coui.icons.CouiIcons

/**
 * Material icons without a close COUI counterpart are intentionally absent; call sites keep the
 * Material glyph for those (Home, Extension/Widgets, Check, Download, Save, Refresh, Fingerprint).
 */
object CouiIconMapping {
    val back: ImageVector @Composable get() = CouiIcons.Outlined.Back
    val backFilled: ImageVector @Composable get() = CouiIcons.Filled.Back
    val more: ImageVector @Composable get() = CouiIcons.Outlined.More
    val moreFilled: ImageVector @Composable get() = CouiIcons.Filled.More
    val search: ImageVector @Composable get() = CouiIcons.Outlined.Search
    val add: ImageVector @Composable get() = CouiIcons.Filled.Add
    val addOutlined: ImageVector @Composable get() = CouiIcons.Outlined.Add
    val close: ImageVector @Composable get() = CouiIcons.Filled.Close
    val closeOutlined: ImageVector @Composable get() = CouiIcons.Outlined.Close
    val setting: ImageVector @Composable get() = CouiIcons.Filled.Setting
    val settingOutlined: ImageVector @Composable get() = CouiIcons.Outlined.Setting
    val edit: ImageVector @Composable get() = CouiIcons.Filled.Pen
    val editOutlined: ImageVector @Composable get() = CouiIcons.Outlined.Pen
    val share: ImageVector @Composable get() = CouiIcons.Filled.Share
    val shareOutlined: ImageVector @Composable get() = CouiIcons.Outlined.Share
    val delete: ImageVector @Composable get() = CouiIcons.Filled.Delete
    val deleteOutlined: ImageVector @Composable get() = CouiIcons.Outlined.Delete
    val info: ImageVector @Composable get() = CouiIcons.Filled.Info
    val infoOutlined: ImageVector @Composable get() = CouiIcons.Outlined.Info
    val photo: ImageVector @Composable get() = CouiIcons.Filled.Photo
    val photoOutlined: ImageVector @Composable get() = CouiIcons.Outlined.Photo
    val favorite: ImageVector @Composable get() = CouiIcons.Filled.Favorite
    val favoriteOutlined: ImageVector @Composable get() = CouiIcons.Outlined.Favorite
    val cloud: ImageVector @Composable get() = CouiIcons.Filled.CloudData
    val cloudOutlined: ImageVector @Composable get() = CouiIcons.Outlined.CloudData
    val filter: ImageVector @Composable get() = CouiIcons.Filled.ListFilter
    val filterOutlined: ImageVector @Composable get() = CouiIcons.Outlined.ListFilter
    val grid: ImageVector @Composable get() = CouiIcons.Filled.Grid
    val darkLight: ImageVector @Composable get() = CouiIcons.Filled.DarkLight
    val darkLightOutlined: ImageVector @Composable get() = CouiIcons.Outlined.DarkLight
    val shieldCheck: ImageVector @Composable get() = CouiIcons.Filled.ShieldCheck
    val shieldUser: ImageVector @Composable get() = CouiIcons.Filled.ShieldUser
    val person: ImageVector @Composable get() = CouiIcons.Filled.UserCircle
    val lock: ImageVector @Composable get() = CouiIcons.Filled.Lock
    val send: ImageVector @Composable get() = CouiIcons.Filled.Send
    val sendOutlined: ImageVector @Composable get() = CouiIcons.Outlined.Send
    val camera: ImageVector @Composable get() = CouiIcons.Filled.Camera
    val cameraOutlined: ImageVector @Composable get() = CouiIcons.Outlined.Camera
    val album: ImageVector @Composable get() = CouiIcons.Filled.Album
    val albumOutlined: ImageVector @Composable get() = CouiIcons.Outlined.Album
    val next: ImageVector @Composable get() = CouiIcons.Outlined.Next
    val popup: ImageVector @Composable get() = CouiIcons.Outlined.Popup
    val translate: ImageVector @Composable get() = CouiIcons.Outlined.Translate
}
