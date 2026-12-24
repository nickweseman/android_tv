package com.tvquest.screensaver.engine

object GonzoBank {

    val IMAGE_KEYS: List<String> = listOf(
        // Angel Gonzos
        "gonzo_super",
        "gonzo_omega",
        // Mythic Gonzos
        "gonzo_crimson",
        "gonzo_minecraft",
        "gonzo_pensal",
        // Legendary Gonzos
        "gonzo_origami",
        "gonzo_gorilla",
        "gonzo_no",
        // Epic Gonzos
        "gonzo_gunzo",
        "gonzo_balls",
        "gonzo_butt",
        "gonzo_lazy",
        "gonzo_gaming",
        "gonzo_mrbeast",
        "gonzo_67",
        "gonzo_prismarine",
        // Rare Gonzos
        "gonzo_muscular",
        "gonzo_chef",
        "gonzo_snacking",
        "gonzo_og",
        "gonzo_og_gonzo",
        "gonzo_fake",
        // Common Gonzos
        "gonzo_basic",
        "gonzo_baby",
        "gonzo_rocky",
        "gonzo_evil",
        "gonzo_oznog",
        // Origonzo Gonzos
        "gonzo_origonzo"
    )

    val questions: List<MultipleChoiceQuestion> = listOf(
        // ---------------------------------------------------------------------
        // Original 8 Picture Rounds (g01 - g08)
        // ---------------------------------------------------------------------
        MultipleChoiceQuestion(
            id = "g01",
            type = ChallengeType.GONZO,
            category = "Common Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Gonzo", "Gunzo", "Lazy Gonzo", "Oznog"),
            correctIndex = 0,
            hint = "This is the pure original shape that every other Gonzo is built off of!",
            funFact = "That's the original Gonzo — the classic Common legend!",
            imageKey = "gonzo_basic"
        ),
        MultipleChoiceQuestion(
            id = "g02",
            type = ChallengeType.GONZO,
            category = "Epic Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Balls Gonzo", "Gunzo", "Gaming Gonzo", "Gonzo"),
            correctIndex = 1,
            hint = "Look at the cute smiley face and the black barrel tip on the right!",
            funFact = "Pew pew! Gunzo is one of the coolest Epic Gonzos!",
            imageKey = "gonzo_gunzo"
        ),
        MultipleChoiceQuestion(
            id = "g03",
            type = ChallengeType.GONZO,
            category = "Epic Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("MrBeast Gonzo", "Butt Gonzo", "Balls Gonzo", "Gaming Gonzo"),
            correctIndex = 2,
            hint = "Two silly cartoon spheres with a giant goofy smiley face!",
            funFact = "Hehe! Balls Gonzo is one of the silliest Epic Gonzos!",
            imageKey = "gonzo_balls"
        ),
        MultipleChoiceQuestion(
            id = "g04",
            type = ChallengeType.GONZO,
            category = "Epic Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Butt Gonzo", "Lazy Gonzo", "Gunzo", "Balls Gonzo"),
            correctIndex = 0,
            hint = "Two silly cartoon cheeks with a goofy smiley face and a little toot puff!",
            funFact = "Toot! Butt Gonzo is definitely the silliest Epic Gonzo!",
            imageKey = "gonzo_butt"
        ),
        MultipleChoiceQuestion(
            id = "g05",
            type = ChallengeType.GONZO,
            category = "Epic Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("67 Gonzo", "Gonzo", "MrBeast Gonzo", "Lazy Gonzo"),
            correctIndex = 3,
            hint = "Pillow, plaid blanket, nightcap, and Zzz... time for a nap!",
            funFact = "Zzz... Lazy Gonzo won't get off the couch for anything!",
            imageKey = "gonzo_lazy"
        ),
        MultipleChoiceQuestion(
            id = "g06",
            type = ChallengeType.GONZO,
            category = "Epic Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Gaming Gonzo", "MrBeast Gonzo", "67 Gonzo", "Gunzo"),
            correctIndex = 0,
            hint = "RGB headset, gaming chair, and a glowing controller!",
            funFact = "GG! Gaming Gonzo is always ready for one more round!",
            imageKey = "gonzo_gaming"
        ),
        MultipleChoiceQuestion(
            id = "g07",
            type = ChallengeType.GONZO,
            category = "Epic Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Balls Gonzo", "MrBeast Gonzo", "Gaming Gonzo", "Butt Gonzo"),
            correctIndex = 1,
            hint = "Blue lightning hoodie, shades, giant mystery prize box, and stacks of cash!",
            funFact = "Huge giveaway energy! MrBeast Gonzo brings the prizes!",
            imageKey = "gonzo_mrbeast"
        ),
        MultipleChoiceQuestion(
            id = "g08",
            type = ChallengeType.GONZO,
            category = "Epic Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Lazy Gonzo", "Gunzo", "67 Gonzo", "Gonzo"),
            correctIndex = 2,
            hint = "Check out the shiny gold chain medallion and the balancing hands!",
            funFact = "Six-seveeeen! 67 Gonzo has maximum Epic style!",
            imageKey = "gonzo_67"
        ),

        // ---------------------------------------------------------------------
        // Original Lore Questions (g09 - g10)
        // ---------------------------------------------------------------------
        MultipleChoiceQuestion(
            id = "g09",
            type = ChallengeType.GONZO,
            category = "Gonzo Lore",
            prompt = "What type of Gonzos are Gunzo, Balls Gonzo, Butt Gonzo, Lazy Gonzo, Gaming Gonzo, MrBeast Gonzo, and 67 Gonzo?",
            choices = listOf("Common", "Rare", "Epic", "Legendary"),
            correctIndex = 2,
            hint = "They sit right above Rare and just below Legendary!",
            funFact = "All seven of those awesome characters are EPIC Gonzos!"
        ),
        MultipleChoiceQuestion(
            id = "g10",
            type = ChallengeType.GONZO,
            category = "Gonzo Lore",
            prompt = "Which basic character are all of the other Gonzos built off of?",
            choices = listOf("Gonzo", "Gunzo", "67 Gonzo", "Oznog"),
            correctIndex = 0,
            hint = "It's the classic original inverted-L character with no accessories!",
            funFact = "Every single Gonzo starts from the classic original Gonzo!"
        ),

        // ---------------------------------------------------------------------
        // Angel Gonzos Picture Rounds (g11 - g12)
        // ---------------------------------------------------------------------
        MultipleChoiceQuestion(
            id = "g11",
            type = ChallengeType.GONZO,
            category = "Angel Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Super Gonzo", "Omega Gonzo", "Muscular Gonzo", "God Gonzo"),
            correctIndex = 0,
            hint = "Glowing halo, angel wings, and a flowing red superhero cape!",
            funFact = "Up, up, and away! Super Gonzo is one of the super-rare Angel Gonzos!",
            imageKey = "gonzo_super"
        ),
        MultipleChoiceQuestion(
            id = "g12",
            type = ChallengeType.GONZO,
            category = "Angel Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Super Gonzo", "Crimson Gonzo", "Omega Gonzo", "OG Gonzo"),
            correctIndex = 2,
            hint = "Golden trim, giant golden angel wings, halo, and swirling cosmic rings!",
            funFact = "Radiant power! Omega Gonzo shines at the Angel Gonzo tier!",
            imageKey = "gonzo_omega"
        ),

        // ---------------------------------------------------------------------
        // Mythic Gonzos Picture Rounds (g13 - g15)
        // ---------------------------------------------------------------------
        MultipleChoiceQuestion(
            id = "g13",
            type = ChallengeType.GONZO,
            category = "Mythic Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Evil Gonzo", "Crimson Gonzo", "Omega Gonzo", "Rocky Gonzo"),
            correctIndex = 1,
            hint = "Glowing deep ruby-red with swirling crimson flames all around!",
            funFact = "Blazing Mythic power! Crimson Gonzo is fiery red!",
            imageKey = "gonzo_crimson"
        ),
        MultipleChoiceQuestion(
            id = "g14",
            type = ChallengeType.GONZO,
            category = "Mythic Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Rocky Gonzo", "Origami Gonzo", "Gaming Gonzo", "Minecraft Gonzo"),
            correctIndex = 3,
            hint = "Grass block top, diamond ore pillar, and a pixelated diamond pickaxe!",
            funFact = "Time to mine diamonds! Minecraft Gonzo is a Mythic Gonzo!",
            imageKey = "gonzo_minecraft"
        ),
        MultipleChoiceQuestion(
            id = "g15",
            type = ChallengeType.GONZO,
            category = "Mythic Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Pensal Gonzo", "Origami Gonzo", "Snacking Gonzo", "N.O. Gonzo"),
            correctIndex = 0,
            hint = "Yellow wooden body, pink eraser bottom, and a freshly sharpened tip!",
            funFact = "Sharpest Gonzo in the Mythic tier — Pensal Gonzo!",
            imageKey = "gonzo_pensal"
        ),

        // ---------------------------------------------------------------------
        // Legendary Gonzos Picture Rounds (g16 - g18)
        // ---------------------------------------------------------------------
        MultipleChoiceQuestion(
            id = "g16",
            type = ChallengeType.GONZO,
            category = "Legendary Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Pensal Gonzo", "Origami Gonzo", "OG", "Gonzo"),
            correctIndex = 1,
            hint = "Folded out of crisp paper with two tiny folded paper cranes!",
            funFact = "Every crease is Legendary! Origami Gonzo is folded to perfection!",
            imageKey = "gonzo_origami"
        ),
        MultipleChoiceQuestion(
            id = "g17",
            type = ChallengeType.GONZO,
            category = "Legendary Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Muscular Gonzo", "Rocky Gonzo", "Gorilla Gonzo", "Evil Gonzo"),
            correctIndex = 2,
            hint = "Fuzzy dark fur, thumping its chest, with a peeled banana floating by!",
            funFact = "King of the jungle! Gorilla Gonzo is a Legendary Gonzo!",
            imageKey = "gonzo_gorilla"
        ),
        MultipleChoiceQuestion(
            id = "g18",
            type = ChallengeType.GONZO,
            category = "Legendary Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Evil Gonzo", "Lazy Gonzo", "Oznog", "N.O. Gonzo"),
            correctIndex = 3,
            hint = "Crossed arms, grumpy pout, and a giant red NO circle-slash behind it!",
            funFact = "Nope, nope, nope! N.O. Gonzo is a Legendary Gonzo!",
            imageKey = "gonzo_no"
        ),

        // ---------------------------------------------------------------------
        // Rare Gonzos Picture Rounds (g19 - g23)
        // ---------------------------------------------------------------------
        MultipleChoiceQuestion(
            id = "g19",
            type = ChallengeType.GONZO,
            category = "Rare Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Muscular Gonzo", "Gorilla Gonzo", "Super Gonzo", "Rocky Gonzo"),
            correctIndex = 0,
            hint = "Red sweatband, giant flexing biceps, and a heavy barbell!",
            funFact = "Do you even lift? Muscular Gonzo is a Rare Gonzo!",
            imageKey = "gonzo_muscular"
        ),
        MultipleChoiceQuestion(
            id = "g20",
            type = ChallengeType.GONZO,
            category = "Rare Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Snacking Gonzo", "Chef Gonzo", "Pizza Gonzo", "OG"),
            correctIndex = 1,
            hint = "Tall chef hat, red neckerchief, wooden spoon, and tossing sizzling veggies!",
            funFact = "Bon appetit! Chef Gonzo is a Rare Gonzo master of the kitchen!",
            imageKey = "gonzo_chef"
        ),
        MultipleChoiceQuestion(
            id = "g21",
            type = ChallengeType.GONZO,
            category = "Rare Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Chef Gonzo", "Lazy Gonzo", "Snacking Gonzo", "Baby Gonzo"),
            correctIndex = 2,
            hint = "Bag of chips, striped popcorn bucket, and munching a giant cookie!",
            funFact = "Crunch, crunch! Snacking Gonzo is always ready for movie night!",
            imageKey = "gonzo_snacking"
        ),
        MultipleChoiceQuestion(
            id = "g22",
            type = ChallengeType.GONZO,
            category = "Rare Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("OG Gonzo", "Gonzo", "Origami Gonzo", "OG"),
            correctIndex = 3,
            hint = "Vintage 1930s retro cartoon style with classic pie-cut eyes and white gloves!",
            funFact = "Old-school classic! OG is a Rare Gonzo from the golden age of cartoons!",
            imageKey = "gonzo_og"
        ),
        MultipleChoiceQuestion(
            id = "g23",
            type = ChallengeType.GONZO,
            category = "Rare Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("OG Gonzo", "67 Gonzo", "MrBeast Gonzo", "OG"),
            correctIndex = 0,
            hint = "Backwards red cap, cool shades, gold chain, and a retro boombox!",
            funFact = "Turn up the beats! OG Gonzo brings Rare throwback style!",
            imageKey = "gonzo_og_gonzo"
        ),

        // ---------------------------------------------------------------------
        // Common Gonzos Picture Rounds (g24 - g27)
        // ---------------------------------------------------------------------
        MultipleChoiceQuestion(
            id = "g24",
            type = ChallengeType.GONZO,
            category = "Common Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Snacking Gonzo", "Baby Gonzo", "Gonzo", "Oznog"),
            correctIndex = 1,
            hint = "Cute diaper with a blue pin, blue pacifier, and a colorful baby rattle!",
            funFact = "Goo-goo ga-ga! Baby Gonzo is the tiniest Common Gonzo!",
            imageKey = "gonzo_baby"
        ),
        MultipleChoiceQuestion(
            id = "g25",
            type = ChallengeType.GONZO,
            category = "Common Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Minecraft Gonzo", "Gorilla Gonzo", "Rocky Gonzo", "Evil Gonzo"),
            correctIndex = 2,
            hint = "Made of cracked grey boulders with little tufts of green moss on top!",
            funFact = "Solid as a stone! Rocky Gonzo is a tough Common Gonzo!",
            imageKey = "gonzo_rocky"
        ),
        MultipleChoiceQuestion(
            id = "g26",
            type = ChallengeType.GONZO,
            category = "Common Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Crimson Gonzo", "N.O. Gonzo", "Oznog", "Evil Gonzo"),
            correctIndex = 3,
            hint = "Dark purple with red devil horns, pointy tail, and a mischievous grin!",
            funFact = "Mwahaha! Evil Gonzo is up to Common mischief!",
            imageKey = "gonzo_evil"
        ),
        MultipleChoiceQuestion(
            id = "g27",
            type = ChallengeType.GONZO,
            category = "Common Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Oznog", "Gonzo", "Evil Gonzo", "Baby Gonzo"),
            correctIndex = 0,
            hint = "Look closely — it's facing BACKWARDS! Spell 'Gonzo' backwards!",
            funFact = "G-O-N-Z-O backwards is O-Z-N-O-G! Oznog is the opposite-day Common Gonzo!",
            imageKey = "gonzo_oznog"
        ),

        // ---------------------------------------------------------------------
        // Rarity Order, Total Count & Type Lore Questions (g28 - g43)
        // ---------------------------------------------------------------------
        MultipleChoiceQuestion(
            id = "g28",
            type = ChallengeType.GONZO,
            category = "Gonzo Lore",
            prompt = "How many official Gonzos are there in total across all 8 rarity tiers?",
            choices = listOf("25", "27", "29", "31"),
            correctIndex = 2,
            hint = "Count them all: 1 God + 2 Angel + 3 Mythic + 3 Legendary + 8 Epic + 6 Rare + 5 Common + 1 Origonzo!",
            funFact = "There are 29 official Gonzos in total — from Original Gonzo (OG) all the way up to God Gonzo!"
        ),
        MultipleChoiceQuestion(
            id = "g29",
            type = ChallengeType.GONZO,
            category = "Gonzo Lore",
            prompt = "What type of Gonzo is Crimson Gonzo?",
            choices = listOf("Legendary", "Mythic", "Epic", "Angel"),
            correctIndex = 1,
            hint = "Crimson Gonzo is in the same tier as Minecraft Gonzo and Pensal Gonzo!",
            funFact = "Crimson Gonzo is a MYTHIC Gonzo — right below Angel Gonzos!"
        ),
        MultipleChoiceQuestion(
            id = "g30",
            type = ChallengeType.GONZO,
            category = "Gonzo Lore",
            prompt = "Which Gonzo is the ONLY character in the rarest tier — God Gonzos?",
            choices = listOf("Omega Gonzo", "Super Gonzo", "God Gonzo", "OG Gonzo"),
            correctIndex = 2,
            hint = "Its name matches the very highest rarity tier!",
            funFact = "God Gonzo stands alone at the very top as the one and only God Gonzo!"
        ),
        MultipleChoiceQuestion(
            id = "g31",
            type = ChallengeType.GONZO,
            category = "Gonzo Lore",
            prompt = "Which Gonzo rarity tier is the MOST RARE of all?",
            choices = listOf("Angel Gonzos", "Mythic Gonzos", "Legendary Gonzos", "God Gonzos"),
            correctIndex = 3,
            hint = "There is only ONE Gonzo in this ultimate top tier!",
            funFact = "From rarest to most common: God → Angel → Mythic → Legendary → Epic → Rare → Common → Origonzo!"
        ),
        MultipleChoiceQuestion(
            id = "g32",
            type = ChallengeType.GONZO,
            category = "Gonzo Lore",
            prompt = "Which Gonzo rarity tier is the second rarest — right below God Gonzos?",
            choices = listOf("Angel Gonzos", "Mythic Gonzos", "Epic Gonzos", "Legendary Gonzos"),
            correctIndex = 0,
            hint = "Super Gonzo and Omega Gonzo belong to this heavenly tier!",
            funFact = "Angel Gonzos (Super Gonzo & Omega Gonzo) are #2 rarest — right beneath God Gonzo!"
        ),
        MultipleChoiceQuestion(
            id = "g33",
            type = ChallengeType.GONZO,
            category = "Gonzo Lore",
            prompt = "What type of Gonzo is Super Gonzo?",
            choices = listOf("Legendary", "Mythic", "Angel", "Epic"),
            correctIndex = 2,
            hint = "Super Gonzo has a glowing halo and wings, just like Omega Gonzo!",
            funFact = "Super Gonzo is an ANGEL Gonzo!"
        ),
        MultipleChoiceQuestion(
            id = "g34",
            type = ChallengeType.GONZO,
            category = "Gonzo Lore",
            prompt = "What type of Gonzo is Omega Gonzo?",
            choices = listOf("Angel", "God", "Mythic", "Rare"),
            correctIndex = 0,
            hint = "Omega Gonzo shares its tier with Super Gonzo!",
            funFact = "Omega Gonzo is one of the two super-rare ANGEL Gonzos!"
        ),
        MultipleChoiceQuestion(
            id = "g35",
            type = ChallengeType.GONZO,
            category = "Gonzo Lore",
            prompt = "What type of Gonzo is Minecraft Gonzo?",
            choices = listOf("Epic", "Legendary", "Mythic", "Rare"),
            correctIndex = 2,
            hint = "Minecraft Gonzo teams up with Crimson Gonzo and Pensal Gonzo!",
            funFact = "Minecraft Gonzo is a MYTHIC Gonzo!"
        ),
        MultipleChoiceQuestion(
            id = "g36",
            type = ChallengeType.GONZO,
            category = "Gonzo Lore",
            prompt = "What type of Gonzo is Pensal Gonzo?",
            choices = listOf("Common", "Rare", "Legendary", "Mythic"),
            correctIndex = 3,
            hint = "Pensal Gonzo is in the same super-high tier as Crimson Gonzo and Minecraft Gonzo!",
            funFact = "Pensal Gonzo is a MYTHIC Gonzo!"
        ),
        MultipleChoiceQuestion(
            id = "g37",
            type = ChallengeType.GONZO,
            category = "Gonzo Lore",
            prompt = "What type of Gonzo is Origami Gonzo?",
            choices = listOf("Rare", "Epic", "Legendary", "Mythic"),
            correctIndex = 2,
            hint = "Origami Gonzo is in the same tier as Gorilla Gonzo and N.O. Gonzo!",
            funFact = "Origami Gonzo is a LEGENDARY Gonzo!"
        ),
        MultipleChoiceQuestion(
            id = "g38",
            type = ChallengeType.GONZO,
            category = "Gonzo Lore",
            prompt = "What type of Gonzo is Gorilla Gonzo?",
            choices = listOf("Legendary", "Epic", "Rare", "Common"),
            correctIndex = 0,
            hint = "Gorilla Gonzo is one tier higher than Epic — alongside Origami Gonzo and N.O. Gonzo!",
            funFact = "Gorilla Gonzo is a LEGENDARY Gonzo!"
        ),
        MultipleChoiceQuestion(
            id = "g39",
            type = ChallengeType.GONZO,
            category = "Gonzo Lore",
            prompt = "What type of Gonzo is Chef Gonzo?",
            choices = listOf("Common", "Rare", "Epic", "Legendary"),
            correctIndex = 1,
            hint = "Chef Gonzo is in the same tier as Muscular Gonzo, Snacking Gonzo, OG, OG Gonzo, and Fake Gonzo!",
            funFact = "Chef Gonzo is a RARE Gonzo!"
        ),
        MultipleChoiceQuestion(
            id = "g40",
            type = ChallengeType.GONZO,
            category = "Gonzo Lore",
            prompt = "What type of Gonzo is Oznog?",
            choices = listOf("Common", "Rare", "Epic", "Mythic"),
            correctIndex = 0,
            hint = "Oznog is in the Common tier with Gonzo, Baby Gonzo, Rocky Gonzo, and Evil Gonzo!",
            funFact = "Oznog is a COMMON Gonzo — and its name is 'Gonzo' spelled backwards!"
        ),

        // ---------------------------------------------------------------------
        // Origonzo Gonzos Picture & Lore Questions (g41 - g43)
        // ---------------------------------------------------------------------
        MultipleChoiceQuestion(
            id = "g41",
            type = ChallengeType.GONZO,
            category = "Origonzo Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Original Gonzo (OG)", "Gonzo", "OG", "OG Gonzo"),
            correctIndex = 0,
            hint = "It has a warm vintage cream finish, a classic smiley face, and a golden star — the one and only Origonzo!",
            funFact = "That's Original Gonzo (OG) — the only character in the Origonzo Gonzos tier!",
            imageKey = "gonzo_origonzo"
        ),
        MultipleChoiceQuestion(
            id = "g42",
            type = ChallengeType.GONZO,
            category = "Gonzo Lore",
            prompt = "Which Gonzo rarity tier sits at the very bottom — even more common than Common Gonzos?",
            choices = listOf("Rare Gonzos", "Common Gonzos", "Origonzo Gonzos", "Epic Gonzos"),
            correctIndex = 2,
            hint = "Its name mixes 'Original' and 'Gonzo' — and it has just one character!",
            funFact = "Origonzo Gonzos sit at the very bottom of the rarity chart, even more common than Common!"
        ),
        MultipleChoiceQuestion(
            id = "g43",
            type = ChallengeType.GONZO,
            category = "Gonzo Lore",
            prompt = "Which Gonzo is the ONLY character in the Origonzo Gonzos tier?",
            choices = listOf("Gonzo", "Original Gonzo (OG)", "Baby Gonzo", "Oznog"),
            correctIndex = 1,
            hint = "It has 'Original' right in its name, plus (OG)!",
            funFact = "Original Gonzo (OG) stands alone in the Origonzo Gonzos tier at the very bottom!"
        ),

        // ---------------------------------------------------------------------
        // Prismarine Gonzo & Fake Gonzo (g44 - g47)
        // ---------------------------------------------------------------------
        MultipleChoiceQuestion(
            id = "g44",
            type = ChallengeType.GONZO,
            category = "Epic Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Minecraft Gonzo", "Crimson Gonzo", "Prismarine Gonzo", "Rocky Gonzo"),
            correctIndex = 2,
            hint = "Sea-green bricks, shiny crystals, and bubbles from deep under the ocean!",
            funFact = "Splash! Prismarine Gonzo is an Epic Gonzo built from sparkling sea bricks!",
            imageKey = "gonzo_prismarine"
        ),
        MultipleChoiceQuestion(
            id = "g45",
            type = ChallengeType.GONZO,
            category = "Rare Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Original Gonzo (OG)", "Fake Gonzo", "Gonzo", "Origami Gonzo"),
            correctIndex = 1,
            hint = "Cardboard, sticky tape, dripping paint... that name tag is NOT telling the truth!",
            funFact = "Busted! Fake Gonzo is a Rare Gonzo pretending to be the real thing!",
            imageKey = "gonzo_fake"
        ),
        MultipleChoiceQuestion(
            id = "g46",
            type = ChallengeType.GONZO,
            category = "Gonzo Lore",
            prompt = "What type of Gonzo is Prismarine Gonzo?",
            choices = listOf("Rare", "Mythic", "Common", "Epic"),
            correctIndex = 3,
            hint = "Prismarine Gonzo is in the same tier as Gunzo, Lazy Gonzo, and Gaming Gonzo!",
            funFact = "Prismarine Gonzo is an EPIC Gonzo!"
        ),
        MultipleChoiceQuestion(
            id = "g47",
            type = ChallengeType.GONZO,
            category = "Gonzo Lore",
            prompt = "What type of Gonzo is Fake Gonzo?",
            choices = listOf("Rare", "Origonzo", "Legendary", "Epic"),
            correctIndex = 0,
            hint = "Fake Gonzo is in the same tier as Chef Gonzo and Muscular Gonzo!",
            funFact = "Fake Gonzo is a RARE Gonzo — a real Rare, even if he's a fake Gonzo!"
        )
    )
}
