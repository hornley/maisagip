package com.maisagip.app.inference

enum class ScanChoice(val label: String, val mode: InspectionMode) {
    Default("Default", InspectionMode.WithoutHusk),
    WithHusk("With husk", InspectionMode.HuskIntact),
    PartialOpen("Partial open", InspectionMode.HuskPartial),
    WithoutHusk("Without husk", InspectionMode.WithoutHusk),
    ;

    val isAvailable: Boolean get() = mode.isAvailable

    val singlePhotoOnly: Boolean get() = mode == InspectionMode.HuskIntact
}
