package bi.apdy.backup.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import bi.apdy.backup.ui.theme.LocalPageColors
import bi.apdy.backup.ui.theme.Tw
import bi.apdy.backup.ui.theme.VaultBrush
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import org.jetbrains.compose.resources.decodeToImageBitmap

// ---------------------------------------------------------------------------
// Layout
// ---------------------------------------------------------------------------

/** Light/dark adaptive page background (`from-slate-50 via-white to-indigo-50/60`). */
@Composable
fun PageBackground(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(LocalPageColors.current.background), content = content)
}

/** Always-dark background of the security pages (`bg-[#0f172a]`). */
@Composable
fun DarkBackground(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Tw.Slate900), content = content)
}

/** Page header card with the uppercase indigo eyebrow, as on every web page. */
@Composable
fun PageHeader(
    eyebrow: String,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    bottom: (@Composable ColumnScope.() -> Unit)? = null
) {
    val c = LocalPageColors.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(c.headerBackground)
            .border(1.dp, c.headerBorder, RoundedCornerShape(24.dp))
            .padding(16.dp)
    ) {
        Eyebrow(eyebrow, c.accent)
        Spacer(Modifier.height(4.dp))
        Text(title, color = c.text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 26.sp)
        if (subtitle != null) {
            Spacer(Modifier.height(8.dp))
            Text(subtitle, color = c.textMuted, fontSize = 13.sp, lineHeight = 19.sp)
        }
        bottom?.invoke(this)
    }
}

/** Header of the dark pages (`from-indigo-950 via-slate-900`). */
@Composable
fun DarkPageHeader(
    eyebrow: String,
    title: String,
    subtitle: String? = null,
    icon: ImageVector = VaultIcons.Lock,
    bottom: (@Composable ColumnScope.() -> Unit)? = null
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(VaultBrush.DarkHeader)
            .border(1.dp, Tw.Indigo400.copy(alpha = 0.15f), RoundedCornerShape(24.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            IconTile(icon, background = Tw.Indigo500.copy(alpha = 0.15f), tint = Tw.Indigo300, size = 48.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Eyebrow(eyebrow, Tw.Indigo300)
                Spacer(Modifier.height(4.dp))
                Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp)
                if (subtitle != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(subtitle, color = Tw.Slate400, fontSize = 13.sp, lineHeight = 19.sp)
                }
            }
        }
        bottom?.invoke(this)
    }
}

@Composable
fun Eyebrow(text: String, color: Color) {
    Text(text.uppercase(), color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
}

/** White / slate-900 card with a border (`rounded-2xl border bg-white`). */
@Composable
fun VaultCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalPageColors.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.card)
            .border(1.dp, c.cardBorder, RoundedCornerShape(16.dp))
            .padding(padding),
        content = content
    )
}

/** Card of the dark pages (`rounded-2xl border border-slate-700 bg-slate-900`). */
@Composable
fun DarkCard(
    modifier: Modifier = Modifier,
    border: Color = Tw.Slate700,
    background: Color = Tw.Slate900,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .border(1.dp, border, RoundedCornerShape(16.dp))
            .padding(20.dp),
        content = content
    )
}

@Composable
fun IconTile(
    icon: ImageVector,
    background: Brush,
    tint: Color = Color.White,
    size: Dp = 44.dp,
    corner: Dp = 14.dp
) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(corner)).background(background),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.48f))
    }
}

@Composable
fun IconTile(icon: ImageVector, background: Color, tint: Color, size: Dp = 44.dp, corner: Dp = 14.dp) =
    IconTile(icon, SolidColor(background), tint, size, corner)

@Composable
fun Avatar(initial: String, size: Dp = 48.dp, corner: Dp = 16.dp, fontSize: Int = 17) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(corner)).background(VaultBrush.Avatar),
        contentAlignment = Alignment.Center
    ) {
        Text(initial, color = Color.White, fontWeight = FontWeight.Bold, fontSize = fontSize.sp)
    }
}

// ---------------------------------------------------------------------------
// Buttons
// ---------------------------------------------------------------------------

/** `bg-gradient-to-r from-blue-600 to-indigo-600` primary button. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    loadingText: String? = null,
    trailingIcon: ImageVector? = null,
    height: Dp = 48.dp
) {
    val active = enabled && !loading
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .background(VaultBrush.PrimaryButton)
            .alpha(if (active) 1f else 0.7f)
            .clickable(enabled = active, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.3f),
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(10.dp))
            }
            Text(
                if (loading && loadingText != null) loadingText else text,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
            if (trailingIcon != null && !loading) {
                Spacer(Modifier.width(8.dp))
                Icon(trailingIcon, null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** Solid indigo / red button (`bg-indigo-600 rounded-xl`). */
@Composable
fun SolidButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Tw.Indigo600,
    contentColor: Color = Color.White,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    height: Dp = 44.dp
) {
    val active = enabled && !loading
    Box(
        modifier
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .background(color)
            .alpha(if (active) 1f else 0.6f)
            .clickable(enabled = active, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(16.dp), color = contentColor, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            } else if (icon != null) {
                Icon(icon, null, tint = contentColor, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, color = contentColor, fontWeight = FontWeight.Bold, fontSize = 13.sp, textAlign = TextAlign.Center, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Bordered secondary button. */
@Composable
fun OutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    borderColor: Color = Tw.Slate700,
    contentColor: Color = Tw.Slate300,
    background: Color = Color.Transparent,
    enabled: Boolean = true,
    height: Dp = 44.dp
) {
    Box(
        modifier
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .alpha(if (enabled) 1f else 0.5f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = contentColor, fontWeight = FontWeight.Bold, fontSize = 13.sp, textAlign = TextAlign.Center, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

/** Round tinted icon button (`p-2 rounded-full bg-green-600/10 text-green-600`). */
@Composable
fun TintedIconButton(
    icon: ImageVector,
    tint: Color,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.1f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(size * 0.45f))
    }
}

@Composable
fun TextLink(text: String, onClick: () -> Unit, color: Color = Tw.Indigo400, modifier: Modifier = Modifier) {
    Text(
        text,
        color = color,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        modifier = modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick).padding(4.dp)
    )
}

// ---------------------------------------------------------------------------
// Inputs
// ---------------------------------------------------------------------------

/** Dark auth input (`auth-input`: slate-800/70, slate-700 border, indigo focus). */
@Composable
fun DarkTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    leadingIcon: ImageVector? = null,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    minLines: Int = 1,
    textStyle: TextStyle = TextStyle(fontSize = 14.sp),
    centered: Boolean = false
) {
    var visible by remember { mutableStateOf(false) }
    Column(modifier) {
        if (label != null) {
            Text(label, color = Tw.Slate300, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    placeholder,
                    color = Tw.Slate400,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = if (centered) TextAlign.Center else TextAlign.Start,
                    style = textStyle
                )
            },
            singleLine = singleLine,
            minLines = minLines,
            textStyle = textStyle.copy(
                color = Color(0xFFF8FAFC),
                textAlign = if (centered) TextAlign.Center else TextAlign.Start
            ),
            shape = RoundedCornerShape(12.dp),
            visualTransformation = if (isPassword && !visible) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (isPassword) KeyboardType.Password else keyboardType,
                autoCorrectEnabled = !isPassword && keyboardType == KeyboardType.Text
            ),
            leadingIcon = leadingIcon?.let {
                {
                    Box(
                        Modifier.padding(start = 6.dp).size(32.dp).clip(RoundedCornerShape(8.dp))
                            .background(Tw.Slate700.copy(alpha = 0.8f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(it, null, tint = Tw.Slate200, modifier = Modifier.size(16.dp))
                    }
                }
            },
            trailingIcon = if (isPassword) {
                {
                    IconButton(onClick = { visible = !visible }) {
                        Icon(
                            if (visible) VaultIcons.EyeOff else VaultIcons.Eye,
                            contentDescription = if (visible) "Hide" else "Show",
                            tint = Tw.Slate400,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            } else null,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Tw.Slate800,
                unfocusedContainerColor = Tw.Slate800.copy(alpha = 0.7f),
                focusedBorderColor = Tw.Indigo500,
                unfocusedBorderColor = Tw.Slate700,
                cursorColor = Tw.Indigo400,
                focusedTextColor = Color(0xFFF8FAFC),
                unfocusedTextColor = Color(0xFFF8FAFC)
            )
        )
    }
}

/** Large centred one-time-code input. */
@Composable
fun CodeField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "6-digit code",
    digitsOnly: Boolean = true,
    maxLength: Int = 6,
    modifier: Modifier = Modifier
) {
    DarkTextField(
        value = value,
        onValueChange = { raw ->
            val cleaned = if (digitsOnly) raw.filter { it.isDigit() } else raw.filter { it.isLetterOrDigit() || it == '-' }
            onValueChange(cleaned.take(maxLength))
        },
        placeholder = placeholder,
        keyboardType = if (digitsOnly) KeyboardType.NumberPassword else KeyboardType.Ascii,
        textStyle = TextStyle(fontSize = 16.sp, letterSpacing = 6.sp, fontWeight = FontWeight.SemiBold),
        centered = true,
        modifier = modifier
    )
}

/** Labelled input of the light pages (`rounded-xl border border-gray-300 px-4 py-3`). */
@Composable
fun PageTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    required: Boolean = false,
    optional: Boolean = false,
    isPassword: Boolean = false,
    minLines: Int = 1,
    monospace: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier
) {
    val c = LocalPageColors.current
    var visible by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        Row {
            Text(label, color = if (c.isDark) Tw.Slate300 else Tw.Slate700, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            if (required) Text(" *", color = Tw.Rose500, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            if (optional) Text(" (optional)", color = Tw.Slate400, fontSize = 13.sp)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(placeholder, color = Tw.Slate400, fontSize = 13.sp) },
            singleLine = minLines == 1,
            minLines = minLines,
            textStyle = TextStyle(
                color = c.text,
                fontSize = if (monospace) 13.sp else 15.sp,
                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default
            ),
            shape = RoundedCornerShape(12.dp),
            visualTransformation = if (isPassword && !visible) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = if (isPassword) KeyboardType.Password else keyboardType),
            trailingIcon = if (isPassword) {
                {
                    IconButton(onClick = { visible = !visible }) {
                        Icon(
                            if (visible) VaultIcons.EyeOff else VaultIcons.Eye,
                            contentDescription = if (visible) "Hide password" else "Show password",
                            tint = Tw.Slate400,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            } else null,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = c.field,
                unfocusedContainerColor = c.field,
                focusedBorderColor = Tw.Blue500,
                unfocusedBorderColor = c.fieldBorder,
                cursorColor = Tw.Indigo500,
                focusedTextColor = c.text,
                unfocusedTextColor = c.text
            )
        )
    }
}

// ---------------------------------------------------------------------------
// Feedback
// ---------------------------------------------------------------------------

enum class BannerKind { Error, Success, Warning, Info }

/** Alert box. [dark] selects the colors used on dark pages and dialogs. */
@Composable
fun Banner(text: String, kind: BannerKind = BannerKind.Error, dark: Boolean = true, modifier: Modifier = Modifier) {
    val (bg, border, fg) = when (kind) {
        BannerKind.Error -> if (dark) Triple(Tw.Red500.copy(0.1f), Tw.Red500.copy(0.3f), Tw.Red300)
        else Triple(Tw.Red50, Color(0xFFFECACA), Tw.Red700)
        BannerKind.Success -> if (dark) Triple(Tw.Emerald400.copy(0.1f), Tw.Emerald400.copy(0.3f), Tw.Emerald300)
        else Triple(Color(0xFFECFDF5), Color(0xFFA7F3D0), Tw.Emerald700)
        BannerKind.Warning -> Triple(Tw.Amber500.copy(0.1f), Tw.Amber500.copy(0.3f), if (dark) Tw.Amber200 else Color(0xFFB45309))
        BannerKind.Info -> Triple(Tw.Indigo500.copy(0.1f), Tw.Indigo400.copy(0.3f), if (dark) Tw.Indigo300 else Tw.Indigo700)
    }
    Text(
        text,
        color = fg,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    )
}

/** Adaptive banner for the light pages. */
@Composable
fun PageBanner(text: String, kind: BannerKind = BannerKind.Error, modifier: Modifier = Modifier) =
    Banner(text, kind, dark = LocalPageColors.current.isDark, modifier = modifier)

@Composable
fun StatusPill(text: String, on: Boolean) {
    Text(
        text,
        color = if (on) Tw.Emerald300 else Tw.Slate400,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (on) Tw.Emerald400.copy(alpha = 0.1f) else Tw.Slate800)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@Composable
fun Badge(text: String, background: Color, foreground: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        color = foreground,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.clip(CircleShape).background(background).padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
fun LoadingCard(text: String) {
    val c = LocalPageColors.current
    VaultCard {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator(color = Tw.Indigo500, strokeWidth = 4.dp, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(16.dp))
            Text(text, color = c.textSubtle, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun EmptyCard(title: String, body: String, icon: ImageVector = VaultIcons.Lock) {
    val c = LocalPageColors.current
    VaultCard(padding = 24.dp) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            IconTile(
                icon,
                background = if (c.isDark) Tw.Indigo500.copy(alpha = 0.1f) else Tw.Indigo50,
                tint = Tw.Slate400,
                size = 64.dp,
                corner = 16.dp
            )
            Spacer(Modifier.height(16.dp))
            Text(title, color = c.text, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(body, color = c.textSubtle, fontSize = 13.sp, lineHeight = 19.sp, textAlign = TextAlign.Center)
        }
    }
}

// ---------------------------------------------------------------------------
// Dialogs
// ---------------------------------------------------------------------------

/** Dark modal (`rounded-2xl border border-slate-700 bg-slate-900`), as the web's master-key and OTP prompts. */
@Composable
fun DarkDialog(
    title: String,
    onDismiss: () -> Unit,
    description: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .padding(16.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Tw.Slate900)
                .border(1.dp, Tw.Slate700, RoundedCornerShape(16.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            if (description != null) Text(description, color = Tw.Slate400, fontSize = 13.sp, lineHeight = 18.sp)
            content()
        }
    }
}

/** Light modal with a colored header bar (`bg-red-50` / `bg-indigo-50`), as the web's edit/delete modals. */
@Composable
fun HeaderDialog(
    title: String,
    onDismiss: () -> Unit,
    accent: Color = Tw.Indigo600,
    icon: ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalPageColors.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .padding(16.dp)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(if (c.isDark) Tw.Gray900 else Color.White)
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(accent.copy(alpha = if (c.isDark) 0.15f else 0.08f))
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (icon != null) {
                    Icon(icon, null, tint = accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(title, color = accent, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(VaultIcons.Close, "Close", tint = accent.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                }
            }
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content
            )
        }
    }
}

/** Two equal buttons at the bottom of a dialog. */
@Composable
fun DialogButtons(
    confirmText: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    confirmColor: Color = Tw.Indigo600,
    loading: Boolean = false,
    enabled: Boolean = true,
    darkCancel: Boolean = true
) {
    val c = LocalPageColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SolidButton(
            confirmText,
            onConfirm,
            modifier = Modifier.weight(1f),
            color = confirmColor,
            loading = loading,
            enabled = enabled
        )
        if (darkCancel) {
            OutlineButton("Cancel", onCancel, modifier = Modifier.weight(1f))
        } else {
            SolidButton(
                "Cancel",
                onCancel,
                modifier = Modifier.weight(1f),
                color = if (c.isDark) Tw.Slate700 else Tw.Slate200,
                contentColor = if (c.isDark) Tw.Slate200 else Tw.Slate800
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Images
// ---------------------------------------------------------------------------

/** Renders a `data:image/png;base64,...` URL, such as the authenticator QR code. */
@OptIn(ExperimentalEncodingApi::class)
@Composable
fun DataUrlImage(dataUrl: String, contentDescription: String, modifier: Modifier = Modifier) {
    val bitmap: ImageBitmap? = remember(dataUrl) {
        runCatching {
            val base64 = dataUrl.substringAfter("base64,", "")
            Base64.decode(base64).decodeToImageBitmap()
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            modifier = modifier.clip(RoundedCornerShape(12.dp)).background(Color.White).padding(12.dp)
        )
    } else {
        Text("QR code unavailable: use the manual key.", color = Tw.Slate400, fontSize = 12.sp)
    }
}

/** QR code and manual key for authenticator enrolment. */
@Composable
fun TotpEnrollment(qrCodeDataUrl: String, manualKey: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        DataUrlImage(qrCodeDataUrl, "Authenticator QR code", Modifier.size(220.dp))
        Spacer(Modifier.height(12.dp))
        Text(
            "Manual key: $manualKey",
            color = Tw.Slate300,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Tw.Slate800).padding(12.dp)
        )
    }
}

/** Backup codes shown once after enabling an authenticator. */
@Composable
fun BackupCodesCard(codes: List<String>) {
    DarkCard(border = Tw.Amber500.copy(alpha = 0.3f), background = Tw.Amber500.copy(alpha = 0.1f)) {
        Text("Save these backup codes now", color = Tw.Amber200, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text("They are shown once and cannot be retrieved again.", color = Tw.Amber200.copy(alpha = 0.7f), fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        codes.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                row.forEach { code ->
                    Text(
                        code,
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(Tw.Slate950)
                            .padding(vertical = 8.dp)
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Formats an API timestamp (`2026-01-02 10:00:00` or ISO) for display. */
fun formatTimestamp(value: String?): String {
    if (value.isNullOrBlank()) return "Unknown time"
    val normalized = value.replace('T', ' ').substringBefore('.').removeSuffix("Z")
    return normalized.take(16) + " UTC"
}
