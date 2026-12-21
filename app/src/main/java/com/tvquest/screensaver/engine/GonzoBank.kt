package com.tvquest.screensaver.engine

object GonzoBank {

    val IMAGE_KEYS: List<String> = listOf(
        "gonzo_basic",
        "gonzo_gunzo",
        "gonzo_balls",
        "gonzo_butt",
        "gonzo_lazy",
        "gonzo_gaming",
        "gonzo_mrbeast",
        "gonzo_67"
    )

    val questions: List<MultipleChoiceQuestion> = listOf(
        MultipleChoiceQuestion(
            id = "g01",
            type = ChallengeType.GONZO,
            category = "Epic Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Gonzo", "Gunzo", "Lazy Gonzo", "67 Gonzo"),
            correctIndex = 0,
            hint = "This is the pure original shape that every other Gonzo is built off of!",
            funFact = "That's the original Gonzo — the classic legend!",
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
            hint = "Count all the bouncing basketballs, soccer balls, and sports gear!",
            funFact = "Game on! Balls Gonzo brings every sport to the party!",
            imageKey = "gonzo_balls"
        ),
        MultipleChoiceQuestion(
            id = "g04",
            type = ChallengeType.GONZO,
            category = "Epic Gonzos",
            prompt = "Which Gonzo is this?",
            choices = listOf("Butt Gonzo", "Lazy Gonzo", "Gunzo", "Balls Gonzo"),
            correctIndex = 0,
            hint = "Look closely behind the bottom-left corner... and that sneaky grin!",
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
        MultipleChoiceQuestion(
            id = "g09",
            type = ChallengeType.GONZO,
            category = "Epic Gonzos",
            prompt = "What type of Gonzos are Gunzo, Balls Gonzo, Butt Gonzo, Lazy Gonzo, Gaming Gonzo, MrBeast Gonzo, and 67 Gonzo?",
            choices = listOf("Common", "Rare", "Epic", "Starter"),
            correctIndex = 2,
            hint = "They are super special — higher than Common and Rare!",
            funFact = "All of these legendary characters are EPIC Gonzos!"
        ),
        MultipleChoiceQuestion(
            id = "g10",
            type = ChallengeType.GONZO,
            category = "Epic Gonzos",
            prompt = "Which basic character are all of the Epic Gonzos built off of?",
            choices = listOf("Gonzo", "Gunzo", "67 Gonzo", "Lazy Gonzo"),
            correctIndex = 0,
            hint = "It's the classic original inverted-L character with no accessories!",
            funFact = "Every single Epic Gonzo starts from the classic original Gonzo!"
        )
    )
}
