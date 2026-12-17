package fr.bulle.sms.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Les styles proposés à l'utilisateur (premier lancement, puis menu ⋮ → Style de l'application). */
enum class AppStyle(val id: String, val label: String, val blurb: String) {
    NORMAL("normal", "Normal", "Le style d'origine : doux et arrondi."),
    ONE_UI("oneui", "One UI", "Liste en bloc arrondi, grand titre qui se réduit, façon réglages Samsung."),
    SAMSUNG_MESSAGES("samsung", "Samsung Messages", "L'appli Messages de Samsung : fond blanc, heure sous les bulles, bouton +."),
    WINDOWS7("win7", "Windows 7", "Verre Aero, boutons dégradés, bulles brillantes, angles nets."),
    IPHONE("iphone", "iPhone", "Titre qui se réduit, bulles à queue, pastille bleue, champ « + »."),
    ;

    companion object {
        fun from(id: String?) = entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

enum class BarKind { NORMAL, LARGE, CENTER, AERO }

/** Où s'affiche l'heure d'un message : dans la bulle, sous la série de bulles, ou façon iOS (en-têtes + « Distribué »). */
enum class TimeStyle { INSIDE, BELOW, BESIDE, IOS }
enum class HeaderKind { PLAIN, CHIP, IOS, RULE }
enum class ListKind { DEFAULT, IOS, AERO }
enum class FabKind { EXTENDED, ROUND, NONE, AERO }
enum class ComposerKind { DEFAULT, IOS, SAMSUNG, AERO }

/** Couleurs du clavier pour un mode (clair ou sombre). */
@Immutable
class KeyColors(
    val board: Color,
    val key: Color,
    val special: Color,
    val accent: Color,
    val ink: Color,
    val accentInk: Color = Color.White,
)

@Immutable
class StyleSpec(
    val style: AppStyle,
    val light: ColorScheme,
    val dark: ColorScheme,
    val shapes: Shapes,
    val bar: BarKind,
    val barGradientLight: List<Color>? = null,
    val barGradientDark: List<Color>? = null,
    val bubbleRadius: Dp,
    val tailRadius: Dp,
    val outBubbleLight: Color? = null,
    val outTextLight: Color? = null,
    val outBubbleDark: Color? = null,
    val outTextDark: Color? = null,
    val bubbleBorderLight: Color? = null,
    val bubbleBorderDark: Color? = null,
    val inputRadius: Dp,
    val listGrouped: Boolean = false,
    val composerPlus: Boolean = false,
    val avatarShape: Shape = CircleShape,
    val avatarPalette: List<Color>? = null,
    val keyRadius: Dp,
    val keyBorderLight: Color? = null,
    val keyBorderDark: Color? = null,
    val keysLight: KeyColors,
    val keysDark: KeyColors,
    // --- détails de mise en page propres à chaque style ---
    val timeStyle: TimeStyle = TimeStyle.INSIDE,
    val header: HeaderKind = HeaderKind.PLAIN,
    val list: ListKind = ListKind.DEFAULT,
    val fab: FabKind = FabKind.EXTENDED,
    val composer: ComposerKind = ComposerKind.DEFAULT,
    val iosTail: Boolean = false,
    val bubbleGloss: Boolean = false,
    val keyShadow: Boolean = false,
    val keyGloss: Boolean = false,
    val callButton: Boolean = false,
    val headerCentered: Boolean = false,
    val fontScale: Float = 1f,
    val boldNames: Boolean = false,
    val previewLines: Int = 1,
    val headerChevron: Boolean = false,
    val personIconForNumbers: Boolean = false,
    val avatarFrame: Boolean = false,
) {
    val typography: Typography = scaledTypography(fontScale)

    fun scheme(dark: Boolean) = if (dark) this.dark else light
    fun keys(dark: Boolean) = if (dark) keysDark else keysLight
    fun keyBorder(dark: Boolean) = if (dark) keyBorderDark else keyBorderLight
    fun bubbleBorder(dark: Boolean) = if (dark) bubbleBorderDark else bubbleBorderLight
    fun outBubble(dark: Boolean) = if (dark) outBubbleDark else outBubbleLight
    fun outText(dark: Boolean) = if (dark) outTextDark else outTextLight
    fun barGradient(dark: Boolean) = if (dark) barGradientDark else barGradientLight
}

private val SAMSUNG_AVATARS = listOf(
    Color(0xFF5CC8B8), Color(0xFF8FB5F0), Color(0xFFE8A46A),
    Color(0xFFB79CE6), Color(0xFFE58FA6), Color(0xFF7FC47F),
)

val LocalStyle = staticCompositionLocalOf { styleSpec(AppStyle.NORMAL) }

private fun scaledTypography(f: Float): Typography {
    val d = Typography()
    if (f == 1f) return d
    fun TextStyle.s() = copy(fontSize = fontSize * f, lineHeight = lineHeight * f)
    return Typography(
        displayLarge = d.displayLarge.s(), displayMedium = d.displayMedium.s(), displaySmall = d.displaySmall.s(),
        headlineLarge = d.headlineLarge.s(), headlineMedium = d.headlineMedium.s(), headlineSmall = d.headlineSmall.s(),
        titleLarge = d.titleLarge.s(), titleMedium = d.titleMedium.s(), titleSmall = d.titleSmall.s(),
        bodyLarge = d.bodyLarge.s(), bodyMedium = d.bodyMedium.s(), bodySmall = d.bodySmall.s(),
        labelLarge = d.labelLarge.s(), labelMedium = d.labelMedium.s(), labelSmall = d.labelSmall.s(),
    )
}

/** Dégradé « verre » Aero : 4 couleurs avec un reflet net au milieu ; sinon dégradé simple. */
fun glassBrush(c: List<Color>): Brush =
    if (c.size == 4) Brush.verticalGradient(0f to c[0], 0.5f to c[1], 0.5f to c[2], 1f to c[3])
    else Brush.verticalGradient(c)

fun styleSpec(style: AppStyle): StyleSpec = when (style) {
    AppStyle.NORMAL -> StyleSpec(
        style = style,
        light = lightColorScheme(
            primary = Color(0xFF1F3A5F), onPrimary = Color.White,
            primaryContainer = Color(0xFFD6E4F7), onPrimaryContainer = Color(0xFF0E2238),
            secondary = Color(0xFFE4572E),
            background = Color(0xFFFBFAF7), surface = Color(0xFFFBFAF7), surfaceVariant = Color(0xFFEDEAE3),
            onSurface = Color(0xFF1B1C1E), onSurfaceVariant = Color(0xFF55585E),
        ),
        dark = darkColorScheme(
            primary = Color(0xFFA9C7F0), onPrimary = Color(0xFF0E2238),
            primaryContainer = Color(0xFF2B4A74), onPrimaryContainer = Color(0xFFD6E4F7),
            secondary = Color(0xFFFF8A65),
            background = Color(0xFF101318), surface = Color(0xFF14171C), surfaceVariant = Color(0xFF262A31),
            onSurface = Color(0xFFE6E7EA), onSurfaceVariant = Color(0xFFA9ADB5),
        ),
        shapes = Shapes(),
        bar = BarKind.NORMAL,
        bubbleRadius = 18.dp, tailRadius = 4.dp,
        inputRadius = 24.dp,
        keyRadius = 8.dp,
        keysLight = KeyColors(Color(0xFFE6E9F0), Color.White, Color(0xFFC9CED9), Color(0xFF1F3A5F), Color(0xFF1B1C1E)),
        keysDark = KeyColors(Color(0xFF1B1E26), Color(0xFF343947), Color(0xFF262A34), Color(0xFF2B4A74), Color(0xFFE6E7EA)),
    )

    AppStyle.ONE_UI -> StyleSpec(
        style = style,
        light = lightColorScheme(
            primary = Color(0xFF3E91FF), onPrimary = Color.White,
            primaryContainer = Color(0xFFD9E8FF), onPrimaryContainer = Color(0xFF0B2B55),
            secondary = Color(0xFFFF7A2E), onSecondary = Color.White,
            background = Color(0xFFF6F6F6), surface = Color(0xFFFFFFFF), surfaceVariant = Color(0xFFE9E9EB),
            onSurface = Color(0xFF111111), onSurfaceVariant = Color(0xFF6B6B6F),
        ),
        dark = darkColorScheme(
            primary = Color(0xFF3E91FF), onPrimary = Color.White,
            primaryContainer = Color(0xFF1D4A8A), onPrimaryContainer = Color(0xFFD9E8FF),
            secondary = Color(0xFFFF7A2E), onSecondary = Color.White,
            background = Color(0xFF000000), surface = Color(0xFF121212), surfaceVariant = Color(0xFF262629),
            onSurface = Color(0xFFF2F2F2), onSurfaceVariant = Color(0xFF9A9AA0),
        ),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(22.dp), large = RoundedCornerShape(28.dp), extraLarge = RoundedCornerShape(34.dp),
        ),
        bar = BarKind.LARGE,
        bubbleRadius = 22.dp, tailRadius = 22.dp,
        outBubbleLight = Color(0xFF3E91FF), outTextLight = Color.White,
        outBubbleDark = Color(0xFF2E6FD0), outTextDark = Color.White,
        inputRadius = 26.dp,
        listGrouped = true, composerPlus = true,
        keyRadius = 14.dp,
        keysLight = KeyColors(Color(0xFFE9EDF4), Color.White, Color(0xFFD5E5F5), Color(0xFF7FD3F7), Color(0xFF111111), Color(0xFF10303F)),
        keysDark = KeyColors(Color(0xFF161618), Color(0xFF2A2A2D), Color(0xFF38383C), Color(0xFF3E91FF), Color(0xFFF2F2F2)),
        timeStyle = TimeStyle.BESIDE, header = HeaderKind.PLAIN, fab = FabKind.ROUND,
        composer = ComposerKind.SAMSUNG, callButton = true, fontScale = 1.04f,
        boldNames = true, previewLines = 2, headerChevron = true, personIconForNumbers = true,
        avatarPalette = SAMSUNG_AVATARS,
    )

    AppStyle.SAMSUNG_MESSAGES -> StyleSpec(
        style = style,
        // d'après les captures de Samsung Messages (One UI 7) : fond bleu pâle, envoi turquoise,
        // pastilles de messages non lus orange, bulles gris / mauve grisé
        light = lightColorScheme(
            primary = Color(0xFF0E9F8E), onPrimary = Color.White,
            primaryContainer = Color(0xFFCFEFE9), onPrimaryContainer = Color(0xFF00352E),
            secondary = Color(0xFFFF7A2E), onSecondary = Color.White,
            background = Color(0xFFDCE8F2), surface = Color(0xFFDCE8F2), surfaceVariant = Color(0xFFE9EDF2),
            surfaceContainer = Color(0xFFF1F4F8),
            onSurface = Color(0xFF1B1B1F), onSurfaceVariant = Color(0xFF6C6F76),
        ),
        dark = darkColorScheme(
            primary = Color(0xFF2BB5A3), onPrimary = Color.White,
            primaryContainer = Color(0xFF0B4F46), onPrimaryContainer = Color(0xFFCFEFE9),
            secondary = Color(0xFFFF7A2E), onSecondary = Color.White,
            background = Color(0xFF000000), surface = Color(0xFF000000), surfaceVariant = Color(0xFF2B2B2E),
            surfaceContainer = Color(0xFF26292F),
            onSurface = Color(0xFFF2F2F2), onSurfaceVariant = Color(0xFF9DA0A6),
        ),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(18.dp), small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(26.dp), extraLarge = RoundedCornerShape(32.dp),
        ),
        bar = BarKind.LARGE,
        bubbleRadius = 20.dp, tailRadius = 20.dp,
        outBubbleLight = Color(0xFF786E86), outTextLight = Color.White,
        outBubbleDark = Color(0xFF5E5675), outTextDark = Color.White,
        inputRadius = 26.dp,
        keyRadius = 14.dp,
        keysLight = KeyColors(Color(0xFFE9EDF4), Color.White, Color(0xFFD5E5F5), Color(0xFF7FD3F7), Color(0xFF111111), Color(0xFF10303F)),
        keysDark = KeyColors(Color(0xFF1B1B1D), Color(0xFF2E2E31), Color(0xFF3A3A3E), Color(0xFF3E91FF), Color(0xFFF2F2F2)),
        timeStyle = TimeStyle.BESIDE, header = HeaderKind.PLAIN, fab = FabKind.ROUND,
        composer = ComposerKind.SAMSUNG, callButton = true, fontScale = 1.04f,
        boldNames = true, previewLines = 2, headerChevron = true, personIconForNumbers = true,
        avatarPalette = SAMSUNG_AVATARS,
    )

    AppStyle.WINDOWS7 -> StyleSpec(
        style = style,
        light = lightColorScheme(
            primary = Color(0xFF2A6CB8), onPrimary = Color.White,
            primaryContainer = Color(0xFFD4E5F8), onPrimaryContainer = Color(0xFF0F2A4A),
            secondary = Color(0xFFE07B00), onSecondary = Color.White,
            background = Color(0xFFC5D6EC), surface = Color(0xFFFFFFFF), surfaceVariant = Color(0xFFFFFFFF),
            onSurface = Color(0xFF1A2433), onSurfaceVariant = Color(0xFF4F6078),
        ),
        dark = darkColorScheme(
            primary = Color(0xFF6DB3F2), onPrimary = Color(0xFF0B1F36),
            primaryContainer = Color(0xFF2B4D7A), onPrimaryContainer = Color(0xFFE2EEFB),
            secondary = Color(0xFFFFA64D), onSecondary = Color.Black,
            background = Color(0xFF1B2D45), surface = Color(0xFF182436), surfaceVariant = Color(0xFF22354E),
            onSurface = Color(0xFFE4ECF7), onSurfaceVariant = Color(0xFF9FB3CC),
        ),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(2.dp), small = RoundedCornerShape(3.dp),
            medium = RoundedCornerShape(4.dp), large = RoundedCornerShape(4.dp), extraLarge = RoundedCornerShape(6.dp),
        ),
        bar = BarKind.AERO,
        // verre Aero : dégradé avec reflet net au milieu (4 couleurs)
        barGradientLight = listOf(Color(0xFFF3F8FE), Color(0xFFDCE9F8), Color(0xFFC8DBF1), Color(0xFFD3E2F5)),
        barGradientDark = listOf(Color(0xFF35507A), Color(0xFF28405F), Color(0xFF1E3351), Color(0xFF223A59)),
        bubbleRadius = 6.dp, tailRadius = 2.dp,
        bubbleBorderLight = Color(0xFFA9C0DD), bubbleBorderDark = Color(0xFF3C5A82),
        inputRadius = 3.dp,
        avatarShape = RoundedCornerShape(4.dp),
        keyRadius = 3.dp,
        keyBorderLight = Color(0xFF8FA9C8), keyBorderDark = Color(0xFF4A6A94),
        keysLight = KeyColors(Color(0xFFC5D6EC), Color(0xFFF4F8FD), Color(0xFFDCE7F5), Color(0xFF2A6CB8), Color(0xFF1A2433)),
        keysDark = KeyColors(Color(0xFF16233A), Color(0xFF2D4466), Color(0xFF223755), Color(0xFF3D7FCC), Color(0xFFE4ECF7)),
        timeStyle = TimeStyle.INSIDE, header = HeaderKind.RULE, list = ListKind.AERO, fab = FabKind.NONE,
        avatarFrame = true,
        composer = ComposerKind.AERO, bubbleGloss = true, keyGloss = true, fontScale = 0.93f,
    )

    AppStyle.IPHONE -> StyleSpec(
        style = style,
        light = lightColorScheme(
            primary = Color(0xFF007AFF), onPrimary = Color.White,
            primaryContainer = Color(0xFFD6E9FF), onPrimaryContainer = Color(0xFF003A75),
            secondary = Color(0xFF007AFF), onSecondary = Color.White,
            background = Color(0xFFFFFFFF), surface = Color(0xFFF9F9F9), surfaceVariant = Color(0xFFE9E9EB),
            onSurface = Color(0xFF000000), onSurfaceVariant = Color(0xFF8A8A8E),
        ),
        dark = darkColorScheme(
            primary = Color(0xFF0A84FF), onPrimary = Color.White,
            primaryContainer = Color(0xFF0A3A70), onPrimaryContainer = Color(0xFFD6E9FF),
            secondary = Color(0xFF0A84FF), onSecondary = Color.White,
            background = Color(0xFF000000), surface = Color(0xFF1C1C1E), surfaceVariant = Color(0xFF26262A),
            onSurface = Color(0xFFFFFFFF), onSurfaceVariant = Color(0xFF98989F),
        ),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(8.dp),
            medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(14.dp), extraLarge = RoundedCornerShape(20.dp),
        ),
        bar = BarKind.CENTER,
        bubbleRadius = 19.dp, tailRadius = 4.dp,
        outBubbleLight = Color(0xFF34C759), outTextLight = Color.White,
        outBubbleDark = Color(0xFF2FB650), outTextDark = Color.White,
        inputRadius = 18.dp,
        avatarPalette = listOf(Color(0xFF9CA3AF)),
        keyRadius = 5.dp,
        keysLight = KeyColors(Color(0xFFD1D4DB), Color.White, Color(0xFFAEB3BF), Color(0xFF007AFF), Color.Black),
        keysDark = KeyColors(Color(0xFF1E1E20), Color(0xFF6B6B70), Color(0xFF47474B), Color(0xFF0A84FF), Color.White),
        timeStyle = TimeStyle.IOS, header = HeaderKind.IOS, list = ListKind.IOS, fab = FabKind.NONE,
        composer = ComposerKind.IOS, iosTail = true, keyShadow = true, headerCentered = true,
    )
}

/** Bouton « nouveau message » : pastille ronde, bouton Aero, ou rien (iPhone : l'icône est dans la barre). */
@Composable
fun StyledFab(onClick: () -> Unit) {
    val spec = LocalStyle.current
    val dark = isSystemInDarkTheme()
    val scheme = MaterialTheme.colorScheme
    when (spec.fab) {
        FabKind.EXTENDED -> ExtendedFloatingActionButton(
            onClick = onClick,
            icon = { Icon(Icons.Default.Edit, null) },
            text = { Text("Nouveau") },
        )
        FabKind.ROUND -> FloatingActionButton(
            onClick = onClick, shape = CircleShape,
            containerColor = scheme.surfaceVariant, contentColor = scheme.onSurface,
        ) { Icon(Icons.Default.AddComment, "Nouveau message") }
        FabKind.NONE -> Unit
        FabKind.AERO -> {
            val shape = RoundedCornerShape(3.dp)
            val glass = spec.barGradient(dark) ?: listOf(scheme.surface, scheme.surface)
            Box(
                Modifier.clip(shape)
                    .background(glassBrush(glass))
                    .border(1.dp, spec.bubbleBorder(dark) ?: scheme.primary, shape)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) { Text("Nouveau message", color = scheme.onSurface) }
        }
    }
}

/**
 * Barre du haut adaptée au style : normale, grand titre qui se réduit (One UI, Samsung Messages),
 * titre centré (iPhone ; grand titre sur la liste), ou verre « Aero » (Windows 7).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StyledTopAppBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    large: Boolean = false,
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    val spec = LocalStyle.current
    val scheme = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    when (spec.bar) {
        BarKind.NORMAL -> TopAppBar(title = title, navigationIcon = navigationIcon, actions = actions)

        BarKind.LARGE -> if (large) LargeTopAppBar(
            title = title,
            navigationIcon = navigationIcon, actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = scheme.background, scrolledContainerColor = scheme.background,
            ),
            scrollBehavior = scrollBehavior,
        ) else TopAppBar(
            title = {
                ProvideTextStyle(MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Normal), title)
            },
            navigationIcon = navigationIcon, actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(containerColor = scheme.background),
        )

        BarKind.CENTER -> if (large) Column {
            LargeTopAppBar(
                title = title,
                navigationIcon = navigationIcon, actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = scheme.background, scrolledContainerColor = scheme.surface,
                ),
                scrollBehavior = scrollBehavior,
            )
        } else Column {
            CenterAlignedTopAppBar(
                title = { ProvideTextStyle(MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), title) },
                navigationIcon = navigationIcon, actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = scheme.surface),
            )
            HorizontalDivider(color = scheme.onSurfaceVariant.copy(alpha = 0.25f), thickness = 0.5.dp)
        }

        BarKind.AERO -> Column {
            val glass = spec.barGradient(dark) ?: listOf(scheme.surface, scheme.surface)
            val glow = if (dark) Color(0xFF9CC3F0).copy(alpha = 0.55f) else Color.White
            Box(
                Modifier.background(glassBrush(glass)).drawBehind {
                    // reflets en biais du verre Aero + liseré clair en haut
                    val w = size.width
                    val h = size.height
                    val a = if (dark) 0.08f else 0.22f
                    drawPath(
                        Path().apply { moveTo(0f, 0f); lineTo(w * 0.42f, 0f); lineTo(w * 0.22f, h); lineTo(0f, h); close() },
                        Color.White.copy(alpha = a),
                    )
                    drawPath(
                        Path().apply { moveTo(w * 0.50f, 0f); lineTo(w * 0.66f, 0f); lineTo(w * 0.46f, h); lineTo(w * 0.30f, h); close() },
                        Color.White.copy(alpha = a * 0.6f),
                    )
                    drawLine(Color.White.copy(alpha = if (dark) 0.25f else 0.8f), Offset(0f, 1f), Offset(w, 1f), 2f)
                },
            ) {
                TopAppBar(
                    title = {
                        ProvideTextStyle(
                            MaterialTheme.typography.titleMedium.copy(shadow = Shadow(glow, Offset.Zero, 12f)),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (large) {
                                    Icon(Icons.Default.ChatBubble, null, Modifier.size(18.dp), scheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                }
                                title()
                            }
                        }
                    },
                    navigationIcon = navigationIcon, actions = actions,
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                )
            }
            HorizontalDivider(color = spec.bubbleBorder(dark) ?: scheme.primary, thickness = 1.dp)
        }
    }
}

/** Bouton rond en verre (flèche « précédent » de l'Explorateur Windows 7). */
@Composable
fun AeroBackGlyph() {
    val dark = isSystemInDarkTheme()
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.size(28.dp).clip(CircleShape)
            .background(
                if (dark) glassBrush(listOf(Color(0xFF4A6A94), Color(0xFF35507A), Color(0xFF2A4163), Color(0xFF2F4A72)))
                else glassBrush(listOf(Color(0xFFF7FAFE), Color(0xFFDCE8F6), Color(0xFFB8CFE8), Color(0xFFC9DBEF))),
            )
            .border(1.dp, if (dark) Color(0xFF6D8FBF) else Color(0xFF5B7BA3), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack, "Retour", Modifier.size(16.dp),
            if (dark) Color.White else c.primary,
        )
    }
}

/** Panneau blanc encadré par le verre (zone de contenu d'une fenêtre Windows 7). */
@Composable
fun Modifier.aeroPanel(): Modifier {
    val spec = LocalStyle.current
    if (spec.bar != BarKind.AERO) return this
    val dark = isSystemInDarkTheme()
    val c = MaterialTheme.colorScheme
    return this.padding(horizontal = 6.dp).padding(bottom = 6.dp)
        .background(c.surface)
        .border(1.dp, spec.bubbleBorder(dark) ?: c.primary)
}

/** Sélection d'une ligne façon liste Windows 7 : dégradé bleu clair, liseré bleu, coins 3 dp. */
fun Modifier.aeroSelected(dark: Boolean): Modifier {
    val shape = RoundedCornerShape(3.dp)
    val g = if (dark) listOf(Color(0xFF35507A), Color(0xFF2B4466), Color(0xFF223A59), Color(0xFF28435F))
    else listOf(Color(0xFFF1F7FD), Color(0xFFDCEBFC), Color(0xFFC1DBFC), Color(0xFFD2E4FB))
    return this.clip(shape).background(glassBrush(g)).border(1.dp, if (dark) Color(0xFF6D8FBF) else Color(0xFF7DA2CE), shape)
}

/** Bouton Windows 7 : verre gris, liseré sombre, coins 3 dp. */
fun Modifier.aeroButton(dark: Boolean): Modifier {
    val shape = RoundedCornerShape(3.dp)
    val g = if (dark) listOf(Color(0xFF3D5A84), Color(0xFF32496B), Color(0xFF283C59), Color(0xFF2C4263))
    else listOf(Color(0xFFF2F2F2), Color(0xFFEBEBEB), Color(0xFFDDDDDD), Color(0xFFCFCFCF))
    return this.clip(shape).background(glassBrush(g)).border(1.dp, if (dark) Color(0xFF6D8FBF) else Color(0xFF707070), shape)
}

/** Barre de commandes de l'Explorateur : « Nouveau message » et « Organiser ▾ » (le menu). */
@Composable
fun AeroCommandBar(onNew: () -> Unit, menuOpen: Boolean, onMenu: (Boolean) -> Unit, menuContent: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val dark = isSystemInDarkTheme()
    val ink = MaterialTheme.colorScheme.onSurface
    val edge = if (dark) Color(0xFF4A6A94) else Color(0xFFA9BFDC)
    val bg = if (dark) listOf(Color(0xFF2A3F5E), Color(0xFF223652)) else listOf(Color(0xFFFFFFFF), Color(0xFFE6EDF7))
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth().background(Brush.verticalGradient(bg)).drawBehind {
            drawLine(edge, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1f)
        }.padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        @Composable
        fun Command(label: String, onClick: () -> Unit) {
            Text(
                label, color = ink, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(3.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
        Command("Nouveau message", onNew)
        Box {
            Command("Organiser ▾") { onMenu(true) }
            androidx.compose.material3.DropdownMenu(expanded = menuOpen, onDismissRequest = { onMenu(false) }) { menuContent() }
        }
    }
}
