package com.zarc.vault.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoAlbum
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * The icon vocabulary of the gallery.
 *
 * The stock Material `filled` set is replaced by the softer `rounded` family,
 * and the one icon the family does not have, an import arrow dropping into a
 * tray, is drawn here so that the toolbar reads as one set instead of a mix.
 */
internal object ZarcIcons {

    /** An arrow dropping into a tray: import into the vault. */
    val Import: ImageVector = ImageVector.Builder(
        name = "ZarcImport",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(10.9f, 3f)
            lineTo(13.1f, 3f)
            lineTo(13.1f, 9.8f)
            lineTo(16f, 6.9f)
            lineTo(17.6f, 8.5f)
            lineTo(12f, 13.9f)
            lineTo(6.4f, 8.5f)
            lineTo(8f, 6.9f)
            lineTo(10.9f, 9.8f)
            close()
        }
        path(fill = SolidColor(Color.Black)) {
            moveTo(4f, 14.8f)
            lineTo(6.2f, 14.8f)
            lineTo(6.2f, 17.8f)
            lineTo(17.8f, 17.8f)
            lineTo(17.8f, 14.8f)
            lineTo(20f, 14.8f)
            lineTo(20f, 20f)
            lineTo(4f, 20f)
            close()
        }
    }.build()

    val Search = Icons.Rounded.Search
    val Close = Icons.Rounded.Close
    val More = Icons.Rounded.MoreHoriz
    val MoreVert = Icons.Rounded.MoreVert
    val Back = Icons.AutoMirrored.Rounded.ArrowBack
    val Check = Icons.Rounded.Check
    val Chevron = Icons.AutoMirrored.Rounded.KeyboardArrowRight

    val Add = Icons.Rounded.Add
    val Roll = Icons.Rounded.PhotoLibrary
    val Albums = Icons.Rounded.PhotoAlbum
    val Menu = Icons.Rounded.Menu

    val Lock = Icons.Rounded.Lock
    val Bin = Icons.Rounded.DeleteOutline
    val EmptyBin = Icons.Rounded.DeleteSweep
    val Settings = Icons.Rounded.Settings

    val Sort = Icons.Rounded.SwapVert
    val Filter = Icons.Rounded.Tune
    val SelectAll = Icons.Rounded.SelectAll
    val Move = Icons.AutoMirrored.Rounded.DriveFileMove
    val Restore = Icons.Rounded.Restore
    val Delete = Icons.Rounded.Delete
    val Edit = Icons.Rounded.Edit
    val DateRange = Icons.Rounded.DateRange
    val Star = Icons.Rounded.Star
    val StarBorder = Icons.Rounded.StarBorder

    val Split = Icons.Rounded.VerticalSplit
    /** A folder icon for the File Explorer menu entry. */
    val Folder: ImageVector = ImageVector.Builder(
        name = "ZarcFolder",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(10f, 4f)
            lineTo(4f, 4f)
            lineTo(4f, 6f)
            lineTo(4f, 18f)
            curveTo(4f, 19.1f, 4.9f, 20f, 6f, 20f)
            lineTo(20f, 20f)
            curveTo(21.1f, 20f, 22f, 19.1f, 22f, 18f)
            lineTo(22f, 8f)
            curveTo(22f, 6.9f, 21.1f, 6f, 20f, 6f)
            lineTo(12f, 6f)
            lineTo(10f, 4f)
            close()
        }
        path(fill = SolidColor(Color.Black)) {
            moveTo(11f, 7f)
            lineTo(13f, 7f)
            lineTo(13f, 13f)
            lineTo(11f, 13f)
            lineTo(11f, 7f)
            close()
        }
    }.build()
    val Swap = Icons.Rounded.SwapHoriz
    val Rotate = Icons.Rounded.RotateRight
    val Flip = Icons.Rounded.Flip
    val OpenWith = Icons.AutoMirrored.Rounded.OpenInNew
    val Shield = Icons.Rounded.Shield
    val Info = Icons.Rounded.Info
    val Download = Import
    val Image = Roll

    val Play = Icons.Rounded.PlayArrow
    val Pause = Icons.Rounded.Pause
    val Video = Icons.Rounded.Videocam
    val VolumeOff = Icons.AutoMirrored.Rounded.VolumeOff
    val VolumeUp = Icons.AutoMirrored.Rounded.VolumeUp
    val Fullscreen = Icons.Rounded.Fullscreen
    val FullscreenExit = Icons.Rounded.FullscreenExit

    val Mail = Icons.Rounded.Email
    val Globe = Icons.Rounded.Language
    val Code = Icons.Rounded.Code

    val Visibility = Icons.Rounded.Visibility
    val VisibilityOff = Icons.Rounded.VisibilityOff

    /** A cloud with an arrow dropping into it: an encrypted backup. */
    val Backup: ImageVector = ImageVector.Builder(
        name = "ZarcBackup",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(19.35f, 10.04f)
            curveTo(18.67f, 6.59f, 15.64f, 4f, 12f, 4f)
            curveTo(9.11f, 4f, 6.6f, 5.64f, 5.35f, 8.04f)
            curveTo(2.34f, 8.36f, 0f, 10.91f, 0f, 14f)
            curveTo(0f, 17.31f, 2.69f, 20f, 6f, 20f)
            lineTo(19f, 20f)
            curveTo(21.76f, 20f, 24f, 17.76f, 24f, 15f)
            curveTo(24f, 12.36f, 21.95f, 10.22f, 19.35f, 10.04f)
            close()
        }
        path(fill = SolidColor(Color.Black)) {
            moveTo(11f, 7f)
            lineTo(13f, 7f)
            lineTo(13f, 13.4f)
            lineTo(15.5f, 13.4f)
            lineTo(12f, 17.4f)
            lineTo(8.5f, 13.4f)
            lineTo(11f, 13.4f)
            close()
        }
    }.build()

    /** An open padlock with a keyhole: the restore of a backup. */
    val RestoreBackup: ImageVector = ImageVector.Builder(
        name = "ZarcRestoreBackup",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 2f)
            curveTo(15.31f, 2f, 18f, 4.69f, 18f, 8f)
            lineTo(18f, 9.5f)
            curveTo(19.56f, 9.5f, 20.86f, 10.4f, 21.45f, 11.7f)
            curveTo(21.79f, 12.5f, 22f, 13.4f, 22f, 14.4f)
            curveTo(22f, 18.1f, 19.1f, 21f, 15.4f, 21f)
            lineTo(8.6f, 21f)
            curveTo(4.9f, 21f, 2f, 18.1f, 2f, 14.4f)
            curveTo(2f, 10.7f, 4.9f, 7.8f, 8.6f, 7.8f)
            lineTo(9f, 7.8f)
            lineTo(9f, 8f)
            curveTo(9f, 10.21f, 11.79f, 10.21f, 11f, 8f)
            close()
        }
    }.build()
}