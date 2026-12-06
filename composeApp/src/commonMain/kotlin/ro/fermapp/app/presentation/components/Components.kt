package ro.fermapp.app.presentation.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import ro.fermapp.app.presentation.theme.Radius
import androidx.compose.ui.semantics.Role
import ro.fermapp.app.presentation.theme.CardShape
import ro.fermapp.app.presentation.theme.ControlShape
import ro.fermapp.app.presentation.theme.Motion
import ro.fermapp.app.presentation.theme.PillShape
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ro.fermapp.app.data.QueryHandle
import ro.fermapp.app.data.Sync
import ro.fermapp.app.data.errorMessage
import ro.fermapp.app.presentation.theme.FarmColors
import ro.fermapp.app.presentation.theme.FarmText
import ro.fermapp.app.presentation.theme.Space

/** The building blocks of the screens: text, panels, sections, fields and badges. */

enum class TextVariant(val style: TextStyle) {
    Display(FarmText.display),
    Title(FarmText.title),
    Subtitle(FarmText.subtitle),
    Body(FarmText.body),
    Small(FarmText.small),
    Figure(FarmText.figure),
}

@Composable
fun Txt(
    text: String,
    variant: TextVariant = TextVariant.Body,
    color: Color? = null,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    align: TextAlign? = null,
) {
    Text(
        text = text,
        style = if (color != null) variant.style.copy(color = color) else variant.style,
        modifier = modifier,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = align,
    )
}

@Composable
fun OfflineBanner() {
    val sync by Sync.flow.collectAsState()
    if (sync.online && sync.pending == 0 && sync.failed == 0) return
    val message = when {
        !sync.online -> "Working offline" + (if (sync.pending > 0) ". ${sync.pending} changes are waiting for a connection" else ". The data shown is the last saved version") + "."
        sync.syncing -> "Sending ${sync.pending} changes."
        sync.failed > 0 -> "${sync.failed} changes were rejected by the server. See the details in Settings."
        else -> "${sync.pending} changes are waiting to be sent."
    }
    Row(
        Modifier.fillMaxWidth().background(if (sync.failed > 0) FarmColors.rust else FarmColors.wheat).padding(horizontal = Space.lg, vertical = Space.sm)
            // The banner changes on its own, so screen readers announce it without the person looking for it.
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Icon(if (sync.online) Icons.Outlined.CloudSync else Icons.Outlined.CloudOff, null, tint = FarmColors.wheatInk, modifier = Modifier.size(16.dp))
        Text(message, style = TextStyle(fontWeight = FontWeight.Medium, fontSize = 13.sp, color = FarmColors.wheatInk), modifier = Modifier.weight(1f))
    }
}

/**
 * A screen with an optional large title and action, pull to refresh and
 * vertical scrolling, on the soil-coloured background.
 */
@Composable
fun Screen(
    title: String? = null,
    /** A small pill above the title that says what the screen is about. */
    eyebrow: String? = null,
    action: (@Composable RowScope.() -> Unit)? = null,
    onRefresh: (() -> Unit)? = null,
    refreshing: Boolean = false,
    scroll: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(FarmColors.loam).then(if (title != null) Modifier.statusBarsPadding() else Modifier)) {
        OfflineBanner()
        val header: @Composable () -> Unit = {
            if (title != null) {
                Column(Modifier.fillMaxWidth().padding(top = Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    if (eyebrow != null) Eyebrow(eyebrow)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Txt(title, TextVariant.Display, modifier = Modifier.weight(1f), maxLines = 1)
                        action?.invoke(this)
                    }
                }
            }
        }
        val body: @Composable () -> Unit = {
            if (scroll) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = Space.lg, end = Space.lg, top = Space.lg, bottom = Space.xxl),
                    verticalArrangement = Arrangement.spacedBy(Space.xl),
                ) {
                    header()
                    content()
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.padding(horizontal = Space.lg)) { header() }
                    content()
                }
            }
        }
        if (onRefresh != null) {
            PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) { body() }
        } else {
            body()
        }
    }
}

/**
 * A card on the soil background. [onClick] makes the whole card tappable with a ripple that
 * stays inside the rounded corners; [border] outlines it in a status colour and [accent] draws
 * a coloured strip along its left edge (priority, severity).
 */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    border: Color? = null,
    accent: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxWidth()
            .clip(CardShape)
            .background(FarmColors.furrow)
            .border(1.dp, border ?: FarmColors.hairline, CardShape)
            .then(if (accent != null) Modifier.drawBehind { drawRect(accent, size = Size(4.dp.toPx(), size.height)) } else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = if (accent != null) Space.lg + 4.dp else Space.lg, end = Space.lg, top = Space.lg, bottom = Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.md),
        content = content,
    )
}

@Composable
fun Section(title: String, action: (@Composable RowScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
        Row(Modifier.heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            Txt(title, TextVariant.Title, modifier = Modifier.weight(1f))
            action?.invoke(this)
        }
        content()
    }
}

@Composable
fun Stat(value: String, label: String, unit: String? = null, color: Color? = null, modifier: Modifier = Modifier, dark: Boolean = false) {
    // The end padding keeps a gap between figures that sit side by side in a wrapping row.
    Column(modifier.widthIn(min = 130.dp).padding(end = Space.md), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = color ?: if (dark) Color.White else FarmColors.chaff)) { append(value) }
                if (unit != null) withStyle(SpanStyle(fontFamily = FarmText.body.fontFamily, fontWeight = FontWeight.Medium, fontSize = 15.sp, letterSpacing = 0.sp, color = if (dark) Color.White.copy(alpha = 0.6f) else FarmColors.straw)) { append(" $unit") }
            },
            style = FarmText.figure,
        )
        Txt(label, TextVariant.Small, color = if (dark) Color.White.copy(alpha = 0.72f) else null)
    }
}

@Composable
fun InfoRow(label: String, value: String, valueColor: Color? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(Space.md)) {
        Txt(label, TextVariant.Small, modifier = Modifier.weight(1f))
        Txt(value, color = valueColor, align = TextAlign.End)
    }
}

@Composable
fun ProgressTrack(percent: Double, color: Color = FarmColors.wheat) {
    val animated by animateFloatAsState((percent.coerceIn(0.0, 100.0) / 100).toFloat(), tween(700, easing = Motion.easeOut))
    val fill by animateColorAsState(color, tween(Motion.standard))
    Box(
        Modifier.fillMaxWidth().height(8.dp).clip(PillShape).background(FarmColors.ridge)
            .semantics { contentDescription = "${percent.toInt()}%" },
    ) {
        Box(Modifier.fillMaxWidth(animated).height(8.dp).clip(PillShape).background(fill))
    }
}

data class ChoiceOption<T>(val value: T, val label: String)

/** Horizontally scrolling chips; one is selected. */
@Composable
fun <T> Choice(options: List<ChoiceOption<T>>, value: T?, onChange: (T) -> Unit, label: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        if (label != null) Txt(label, TextVariant.Small)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            options.forEach { option ->
                val selected = option.value == value
                // The selection slides between chips as a colour change rather than a jump.
                val background by animateColorAsState(if (selected) FarmColors.wheat else FarmColors.furrow, tween(Motion.standard))
                val outline by animateColorAsState(if (selected) FarmColors.wheat else FarmColors.line, tween(Motion.standard))
                val ink by animateColorAsState(if (selected) FarmColors.wheatInk else FarmColors.chaff, tween(Motion.standard))
                Box(
                    Modifier.heightIn(min = 48.dp).clip(PillShape)
                        .background(background)
                        .border(1.dp, outline, PillShape)
                        .selectable(selected = selected, role = Role.RadioButton) { onChange(option.value) }
                        .padding(horizontal = Space.lg),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(option.label, style = TextStyle(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, fontSize = 14.sp, color = ink))
                }
            }
        }
    }
}

@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    singleLine: Boolean = true,
    supporting: String? = null,
    /** The keyboard's action key: Next moves to the following field, Done runs [onDone]. */
    imeAction: ImeAction = ImeAction.Default,
    onDone: (() -> Unit)? = null,
) {
    // A password can be shown while typing, so a mistake is seen before the form is sent.
    var revealed by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = onDone?.let { done -> { done() } }),
        visualTransformation = if (password && !revealed) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (password) {
            {
                IconButton(onClick = { revealed = !revealed }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        if (revealed) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (revealed) "Hide password" else "Show password",
                        tint = FarmColors.straw,
                    )
                }
            }
        } else null,
        supportingText = supporting?.let { { Text(it) } },
        shape = ControlShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = FarmColors.furrow,
            unfocusedContainerColor = FarmColors.furrow,
            focusedBorderColor = FarmColors.wheat,
            unfocusedBorderColor = FarmColors.line,
            focusedLabelColor = FarmColors.wheat,
            cursorColor = FarmColors.wheat,
        ),
    )
}

@Composable
fun Empty(icon: ImageVector, title: String, hint: String? = null, tint: Color = FarmColors.straw, action: (@Composable () -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = Space.xxl, horizontal = Space.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        // The icon sits in a soft disc, so an empty screen still has a clear focal point.
        Box(Modifier.size(72.dp).clip(CircleShape).background(FarmColors.furrow).border(1.dp, FarmColors.hairline, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(32.dp))
        }
        Txt(title, TextVariant.Subtitle, align = TextAlign.Center, modifier = Modifier.padding(top = Space.xs))
        if (hint != null) Txt(hint, TextVariant.Small, align = TextAlign.Center, modifier = Modifier.widthIn(max = 320.dp))
        if (action != null) Box(Modifier.padding(top = Space.sm)) { action() }
    }
}

private enum class QueryPhase { LOADING, ERROR, READY }

/**
 * Loading and error states for any query. The first load shows the shape of the panels that
 * are coming; the content then fades in over it instead of popping into place.
 */
@Composable
fun <T> QueryContent(query: QueryHandle<T>, skeletonPanels: Int = 3, content: @Composable (T) -> Unit) {
    val data = query.data
    val phase = when {
        data != null -> QueryPhase.READY
        query.state.isError -> QueryPhase.ERROR
        else -> QueryPhase.LOADING
    }
    Crossfade(phase, animationSpec = tween(Motion.standard), label = "query") { shown ->
        when (shown) {
            QueryPhase.READY -> query.data?.let { content(it) }
            QueryPhase.ERROR -> Empty(
                Icons.Outlined.ErrorOutline,
                "The data could not be loaded",
                query.state.error?.let(::errorMessage),
                tint = FarmColors.rust,
            ) { OutlinedButton(onClick = { query.refetch() }) { Text("Try again") } }
            QueryPhase.LOADING -> LoadingSkeleton(skeletonPanels)
        }
    }
}

@Composable
fun IconAction(icon: ImageVector, label: String, onClick: () -> Unit, tint: Color = FarmColors.chaff) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(icon, contentDescription = label, tint = tint)
    }
}

/** A small rounded label, used for statuses and categories. */
@Composable
fun Badge(text: String, color: Color, onColor: Color = Color.White) {
    Box(Modifier.clip(PillShape).background(color).padding(horizontal = 10.dp, vertical = 3.dp)) {
        Text(text, style = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, color = onColor), maxLines = 1, softWrap = false)
    }
}

/** Two or more stats side by side, wrapping on narrow screens. */
@Composable
fun StatRow(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.md), content = content)
}

/** A tappable list row with a title, a subtitle and optional trailing content. */
@Composable
fun ListItemRow(
    title: String,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(CardShape).background(FarmColors.furrow)
            .border(1.dp, FarmColors.hairline, CardShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(PaddingValues(horizontal = Space.lg, vertical = Space.md)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Txt(title, TextVariant.Subtitle, maxLines = 2)
            if (subtitle != null) Txt(subtitle, TextVariant.Small, maxLines = 3)
        }
        trailing?.invoke()
    }
}

/** A small pill label that introduces a title or a panel, such as "Season 2026". */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, dark: Boolean = false) {
    Box(
        modifier.clip(PillShape)
            .background(if (dark) Color.White.copy(alpha = 0.12f) else FarmColors.furrow)
            .border(1.dp, if (dark) Color.White.copy(alpha = 0.16f) else FarmColors.hairline, PillShape)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Text(text, style = FarmText.label.copy(color = if (dark) Color.White else FarmColors.chaff, letterSpacing = 0.sp), maxLines = 1)
    }
}

/**
 * The headline panel of a screen: deep pine with light ink and a soft lime glow in its corner.
 * Text inside reads white by default; use lime for the one figure or action that matters most.
 */
@Composable
fun HeroPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth()
            .clip(RoundedCornerShape(Radius.xl))
            .background(Brush.linearGradient(listOf(FarmColors.pineSoft, FarmColors.pine)))
            .drawBehind {
                drawCircle(
                    Brush.radialGradient(listOf(FarmColors.lime.copy(alpha = 0.22f), Color.Transparent), center = Offset(size.width, 0f), radius = size.width * 0.7f),
                    radius = size.width * 0.7f,
                    center = Offset(size.width, 0f),
                )
            }
            .padding(Space.xl),
        verticalArrangement = Arrangement.spacedBy(Space.lg),
    ) {
        CompositionLocalProvider(LocalContentColor provides Color.White) { content() }
    }
}

/** The main call to action: a lime pill with an arrow. */
@Composable
fun CtaButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector = Icons.AutoMirrored.Outlined.ArrowForward) {
    Row(
        modifier.heightIn(min = 48.dp).clip(PillShape).background(FarmColors.lime)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(label, style = FarmText.subtitle.copy(color = FarmColors.limeInk), maxLines = 1)
        Icon(icon, null, tint = FarmColors.limeInk, modifier = Modifier.size(18.dp))
    }
}
