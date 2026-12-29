package ua.corvus.dock.feature.appearance

import androidx.annotation.StringRes
import ua.corvus.dock.R
import ua.corvus.dock.settings.DockShape
import ua.corvus.dock.settings.EmblemKind
import ua.corvus.dock.settings.SkinId

data class SkinDefinition(
    val id: String,
    @StringRes val nameRes: Int,
    val primaryColor: Int,
    val accentColor: Int,
    val defaultEmblem: EmblemKind,
    val defaultEmblemColor: Int,
    val defaultShape: DockShape = DockShape.CIRCLE,
)

object SkinCatalog {
    val defaultSkinId: String = SkinId.CROW_WING.id

    val all: List<SkinDefinition> = listOf(
        SkinDefinition(
            id = SkinId.CROW_WING.id,
            nameRes = R.string.skin_pero,
            primaryColor = 0xFF0E1016.toInt(),
            accentColor = 0xFF8A5FC4.toInt(),
            defaultEmblem = EmblemKind.DOT,
            defaultEmblemColor = 0xFFE9EAF2.toInt(),
        ),
        SkinDefinition(
            id = SkinId.PUPIL.id,
            nameRes = R.string.skin_pupil,
            primaryColor = 0xFF171B30.toInt(),
            accentColor = 0xFF8A5FC4.toInt(),
            defaultEmblem = EmblemKind.DOT,
            defaultEmblemColor = 0xFFE9EAF2.toInt(),
        ),
        SkinDefinition(
            id = SkinId.FACETS.id,
            nameRes = R.string.skin_facets,
            primaryColor = 0xFF0A0B11.toInt(),
            accentColor = 0xFF7F8CD0.toInt(),
            defaultEmblem = EmblemKind.DOT,
            defaultEmblemColor = 0xFFE9EAF2.toInt(),
        ),
        SkinDefinition(
            id = SkinId.HUAWEI_CLASSIC.id,
            nameRes = R.string.skin_huawei_classic,
            primaryColor = 0xFFF2F3F5.toInt(),
            accentColor = 0xFF9AA3B5.toInt(),
            defaultEmblem = EmblemKind.NONE,
            defaultEmblemColor = 0xFF7F889B.toInt(),
        ),
        SkinDefinition(
            id = SkinId.GLASS.id,
            nameRes = R.string.skin_glass,
            primaryColor = 0xFFFFFFFF.toInt(),
            accentColor = 0xFF6C4AD0.toInt(),
            defaultEmblem = EmblemKind.NONE,
            defaultEmblemColor = 0xFFFFFFFF.toInt(),
        ),
        SkinDefinition(
            id = SkinId.TITAN.id,
            nameRes = R.string.skin_titan,
            primaryColor = 0xFF9AA3B5.toInt(),
            accentColor = 0xFF4A505C.toInt(),
            defaultEmblem = EmblemKind.NONE,
            defaultEmblemColor = 0xFFDCE1EA.toInt(),
        ),
        SkinDefinition(
            id = SkinId.AMBER.id,
            nameRes = R.string.skin_amber,
            primaryColor = 0xFFE0A030.toInt(),
            accentColor = 0xFF5A3608.toInt(),
            defaultEmblem = EmblemKind.NONE,
            defaultEmblemColor = 0xFFFFE4A6.toInt(),
        ),
        SkinDefinition(
            id = SkinId.TACTICAL.id,
            nameRes = R.string.skin_tactical,
            primaryColor = 0xFF5B6236.toInt(),
            accentColor = 0xFF1F2214.toInt(),
            defaultEmblem = EmblemKind.NONE,
            defaultEmblemColor = 0xFFC6CE98.toInt(),
        ),
        SkinDefinition(
            id = SkinId.ECLIPSE.id,
            nameRes = R.string.skin_eclipse,
            primaryColor = 0xFF090A10.toInt(),
            accentColor = 0xFFA98FD0.toInt(),
            defaultEmblem = EmblemKind.NONE,
            defaultEmblemColor = 0xFFE9EAF2.toInt(),
        ),
        SkinDefinition(
            id = SkinId.RAVEN.id,
            nameRes = R.string.skin_raven,
            primaryColor = 0xFF151622.toInt(),
            accentColor = 0xFF6B4E9E.toInt(),
            defaultEmblem = EmblemKind.CROW,
            defaultEmblemColor = 0xFFB9C0F0.toInt(),
        ),
    )

    private val byId: Map<String, SkinDefinition> = all.associateBy { it.id }

    fun forId(rawId: String?): SkinDefinition {
        return byId[rawId] ?: byId.getValue(defaultSkinId)
    }

    fun contains(rawId: String?): Boolean = rawId != null && rawId in byId
}
