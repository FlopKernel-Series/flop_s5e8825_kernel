package me.weishu.kernelsu.data.model

/**
 * Component skin of the whole manager.
 *
 * [MATERIAL] is the default look, keeping the Material components.
 * [COUI] renders the COUI component set on top of the same colour scheme.
 */
object UiSkin {
    const val MATERIAL = "material"
    const val COUI = "coui"

    fun fromValue(value: String?): String = when (value) {
        COUI -> COUI
        else -> MATERIAL
    }

    val supported: List<String> = listOf(COUI, MATERIAL)
}
