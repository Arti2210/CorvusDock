package ua.corvus.dock.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import ua.corvus.dock.R
import ua.corvus.dock.core.SettingsSection

enum class SettingsMenuGroup(@StringRes val titleRes: Int) {
    OVERVIEW(R.string.n02_group_overview),
    APPEARANCE(R.string.n02_group_appearance),
    CONTROLS(R.string.n02_group_controls),
    SYSTEM(R.string.n02_group_system),
    EXTRA(R.string.n02_group_extra),
}

data class SettingsMenuMeta(
    val group: SettingsMenuGroup,
    @DrawableRes val iconRes: Int,
    val onMainScreen: Boolean = false,
)

data class SettingsMenuStatus(
    @StringRes val textRes: Int,
    val args: List<Any> = emptyList(),
)

object SettingsMenuModel {
    const val HOME_ID: String = "n02-home"

    val primaryOrder: List<String> = listOf("size", "appearance", "m06_theme", "m02-gestures")

    private val primaryIds: Set<String> = primaryOrder.toSet()

    val homeMeta: SettingsMenuMeta = SettingsMenuMeta(
        group = SettingsMenuGroup.OVERVIEW,
        iconRes = R.drawable.ic_n02_home,
        onMainScreen = true,
    )

    private val known: Map<String, SettingsMenuMeta> = mapOf(
        "size" to SettingsMenuMeta(
            group = SettingsMenuGroup.APPEARANCE,
            iconRes = R.drawable.ic_n02_size,
            onMainScreen = true,
        ),
        "appearance" to SettingsMenuMeta(
            group = SettingsMenuGroup.APPEARANCE,
            iconRes = R.drawable.ic_n02_appearance,
            onMainScreen = true,
        ),
        "m06_theme" to SettingsMenuMeta(
            group = SettingsMenuGroup.APPEARANCE,
            iconRes = R.drawable.ic_n02_theme,
            onMainScreen = true,
        ),
        "m02-gestures" to SettingsMenuMeta(
            group = SettingsMenuGroup.CONTROLS,
            iconRes = R.drawable.ic_n02_actions,
            onMainScreen = true,
        ),
        "gestures" to SettingsMenuMeta(
            group = SettingsMenuGroup.CONTROLS,
            iconRes = R.drawable.ic_n02_gestures,
        ),
        "m10-menu" to SettingsMenuMeta(
            group = SettingsMenuGroup.CONTROLS,
            iconRes = R.drawable.ic_n02_menu_section,
        ),
        "position" to SettingsMenuMeta(
            group = SettingsMenuGroup.CONTROLS,
            iconRes = R.drawable.ic_n02_position,
        ),
        "autohide" to SettingsMenuMeta(
            group = SettingsMenuGroup.CONTROLS,
            iconRes = R.drawable.ic_n02_autohide,
        ),
        "clearbg" to SettingsMenuMeta(
            group = SettingsMenuGroup.CONTROLS,
            iconRes = R.drawable.ic_n02_clearbg,
        ),
        "m08_enable" to SettingsMenuMeta(
            group = SettingsMenuGroup.SYSTEM,
            iconRes = R.drawable.ic_n02_enable,
        ),
        "permissions_wizard" to SettingsMenuMeta(
            group = SettingsMenuGroup.SYSTEM,
            iconRes = R.drawable.ic_n02_permissions,
        ),
        "m12_feedback" to SettingsMenuMeta(
            group = SettingsMenuGroup.SYSTEM,
            iconRes = R.drawable.ic_n02_feedback,
        ),
        "m12_system" to SettingsMenuMeta(
            group = SettingsMenuGroup.SYSTEM,
            iconRes = R.drawable.ic_n02_system,
        ),
    )

    private val fallbackMeta = SettingsMenuMeta(
        group = SettingsMenuGroup.EXTRA,
        iconRes = R.drawable.ic_n02_section,
    )

    fun metaFor(sectionId: String): SettingsMenuMeta = known[sectionId] ?: fallbackMeta

    fun isPrimary(sectionId: String): Boolean = sectionId in primaryIds

    fun primarySections(sections: List<SettingsSection>): List<SettingsSection> {
        val byId = sections.associateBy { it.id }
        return primaryOrder.mapNotNull { byId[it] }
    }

    fun orderedGroups(sections: List<SettingsSection>): List<Pair<SettingsMenuGroup, List<SettingsSection>>> {
        val grouped = sections.groupBy { metaFor(it.id).group }
        return SettingsMenuGroup.entries.mapNotNull { group ->
            val entries = grouped[group].orEmpty()
            if (entries.isEmpty()) null else group to entries
        }
    }
}
