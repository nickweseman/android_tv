package com.tvquest.screensaver.engine

/** One collectible Gonzo. A blank [imageKey] means there is no art for it yet. */
data class GonzoCharacter(val name: String, val imageKey: String = "")

/** An official Gonzo paired with its rarity tier. Lower [tierRank] means rarer (0 = God). */
data class RankedGonzo(
    val gonzo: GonzoCharacter,
    val tierName: String,
    val tierColorHex: String,
    val tierRank: Int
)

data class GonzoTier(val name: String, val colorHex: String, val gonzos: List<GonzoCharacter>)

/** All 29 official Gonzos by rarity (rarest first), plus the bonus Pizza Gonzo. */
object GonzoRoster {

    val officialTiers: List<GonzoTier> = listOf(
        GonzoTier("God", "#FDE047", listOf(GonzoCharacter("God Gonzo"))),
        GonzoTier(
            "Angel", "#7DD3FC",
            listOf(
                GonzoCharacter("Super Gonzo", "gonzo_super"),
                GonzoCharacter("Omega Gonzo", "gonzo_omega")
            )
        ),
        GonzoTier(
            "Mythic", "#FB7185",
            listOf(
                GonzoCharacter("Crimson Gonzo", "gonzo_crimson"),
                GonzoCharacter("Minecraft Gonzo", "gonzo_minecraft"),
                GonzoCharacter("Pensal Gonzo", "gonzo_pensal")
            )
        ),
        GonzoTier(
            "Legendary", "#FBBF24",
            listOf(
                GonzoCharacter("Origami Gonzo", "gonzo_origami"),
                GonzoCharacter("Gorilla Gonzo", "gonzo_gorilla"),
                GonzoCharacter("N.O. Gonzo", "gonzo_no")
            )
        ),
        GonzoTier(
            "Epic", "#C084FC",
            listOf(
                GonzoCharacter("Gunzo", "gonzo_gunzo"),
                GonzoCharacter("Balls Gonzo", "gonzo_balls"),
                GonzoCharacter("Butt Gonzo", "gonzo_butt"),
                GonzoCharacter("Lazy Gonzo", "gonzo_lazy"),
                GonzoCharacter("Gaming Gonzo", "gonzo_gaming"),
                GonzoCharacter("MrBeast Gonzo", "gonzo_mrbeast"),
                GonzoCharacter("67 Gonzo", "gonzo_67"),
                GonzoCharacter("Prismarine Gonzo", "gonzo_prismarine")
            )
        ),
        GonzoTier(
            "Rare", "#60A5FA",
            listOf(
                GonzoCharacter("Muscular Gonzo", "gonzo_muscular"),
                GonzoCharacter("Chef Gonzo", "gonzo_chef"),
                GonzoCharacter("Snacking Gonzo", "gonzo_snacking"),
                GonzoCharacter("OG", "gonzo_og"),
                GonzoCharacter("OG Gonzo", "gonzo_og_gonzo"),
                GonzoCharacter("Fake Gonzo", "gonzo_fake")
            )
        ),
        GonzoTier(
            "Common", "#34D399",
            listOf(
                GonzoCharacter("Gonzo", "gonzo_basic"),
                GonzoCharacter("Baby Gonzo", "gonzo_baby"),
                GonzoCharacter("Rocky Gonzo", "gonzo_rocky"),
                GonzoCharacter("Evil Gonzo", "gonzo_evil"),
                GonzoCharacter("Oznog", "gonzo_oznog")
            )
        ),
        GonzoTier("Origonzo", "#CBD5E1", listOf(GonzoCharacter("Original Gonzo", "gonzo_origonzo")))
    )

    val bonusTier = GonzoTier("Bonus", "#F472B6", listOf(GonzoCharacter("Pizza Gonzo", "gonzo_pizza")))

    /** Everyone who can appear in a picture game: the whole cast except Gonzos still waiting for art. */
    val withArt: List<GonzoCharacter> = (officialTiers + bonusTier).flatMap { it.gonzos }.filter { it.imageKey.isNotEmpty() }

    /** Official Gonzos with art, paired with their rarity tier (excludes Bonus tier which has no rank). */
    val officialWithArt: List<RankedGonzo> = officialTiers.flatMapIndexed { rank, tier ->
        tier.gonzos.filter { it.imageKey.isNotEmpty() }.map { RankedGonzo(it, tier.name, tier.colorHex, rank) }
    }

    /** Gallery rows: 9, 9 and 12 tiles. 12 is the most that fits a 960dp-wide screen at the gallery's tile size. */
    val galleryRows: List<List<GonzoTier>> = listOf(
        officialTiers.subList(0, 4),
        listOf(officialTiers[4], bonusTier),
        officialTiers.subList(5, 8)
    )
}
