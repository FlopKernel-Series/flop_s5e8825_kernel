package me.weishu.kernelsu.data.model

enum class HomeBadge(val label: String? = null) {
    Automatic,
    Lkm("LKM"),
    Gki("GKI"),
    NonGki("N-GKI"),
    Oki("OKI"),
    BuiltIn("Built-In"),
    Custom;

    companion object {
        fun fromPreference(value: String?): HomeBadge = entries.firstOrNull { it.name == value } ?: Automatic
    }
}
