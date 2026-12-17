package com.maisagip.app.inference

enum class InspectionMode(val key: String, val label: String, val shortLabel: String) {
    WithoutHusk("WithoutHusk", "Without husk", "No husk"),
    HuskPartial("HuskPartial", "With husk – partially removed", "Partial husk"),
    HuskIntact("HuskIntact", "With husk – intact", "Intact husk"),
    ;

    val isAvailable: Boolean get() = this != HuskPartial

    companion object {
        fun fromKey(key: String?): InspectionMode = entries.firstOrNull { it.key == key } ?: WithoutHusk
    }
}
