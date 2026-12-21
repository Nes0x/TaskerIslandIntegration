package pl.nes0x.taskerislandintegration.configuration

data class SurfaceRow(val label: String = "", val value: String = "") {
    companion object {
        fun parse(raw: String): List<SurfaceRow> =
            pairs(raw, "label", "value").map { (label, value) -> SurfaceRow(label, value) }
    }
}
