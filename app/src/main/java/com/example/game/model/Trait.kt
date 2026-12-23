package com.example.game.model

enum class Trait(val displayName: String, val clueHint: String) {
    TOP_HAT("Top Hat", "A tall hat silhouette"),
    SCARF("Scarf", "A cozy knitted scarf"),
    GLASSES("Glasses", "Round brass spectacles"),
    MONOCLE("Monocle", "A golden single lens"),
    BOWTIE("Bowtie", "A crisp silk bowtie"),
    FLOWER("Flower", "A bright lapel daisy"),
    UMBRELLA("Umbrella", "A striped umbrella"),
    CANE("Cane", "A curved walking cane"),
    NECKLACE("Necklace", "A strand of pearls"),
    WATCH("Watch", "A gold pocket watch"),
    GLOVES("Gloves", "Buttoned dress gloves"),
    BRIEFCASE("Briefcase", "A leather satchel"),
}

enum class ClueStatus {
    UNKNOWN,
    PRESENT,   // Guilty fox HAS this trait (green)
    ABSENT,    // Guilty fox does NOT have this trait (red)
}
