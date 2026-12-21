package com.tvquest.screensaver.engine

object ContentBank {

    val riddles: List<MultipleChoiceQuestion> by lazy { baseRiddles + ContentBankExtra.extraRiddles }

    val trivia: List<MultipleChoiceQuestion> by lazy { baseTrivia + ContentBankExtra.extraTrivia }

    val allQuestions: List<MultipleChoiceQuestion>
        get() = riddles + trivia

    private val baseRiddles: List<MultipleChoiceQuestion> = listOf(
        MultipleChoiceQuestion(
            id = "r01",
            type = ChallengeType.RIDDLE,
            category = "Classic Riddle",
            prompt = "What has hands and a face, but can never clap or smile?",
            choices = listOf("A clock", "A statue", "A snowman", "A robot"),
            correctIndex = 0,
            hint = "Check the wall when you want to know if it is bedtime!",
            funFact = "The word 'clock' comes from an old word meaning 'bell' because early clocks chimed the hour."
        ),
        MultipleChoiceQuestion(
            id = "r02",
            type = ChallengeType.RIDDLE,
            category = "Classic Riddle",
            prompt = "What gets wetter and wetter the more it dries?",
            choices = listOf("A sponge", "A towel", "A puddle", "A raincoat"),
            correctIndex = 1,
            hint = "You reach for it right after getting out of the shower or pool.",
            funFact = "Terrycloth towels have thousands of tiny cotton loops that trap water droplets."
        ),
        MultipleChoiceQuestion(
            id = "r03",
            type = ChallengeType.RIDDLE,
            category = "Word Play",
            prompt = "What has keys that open no locks, space but no room, and lets you enter without going inside?",
            choices = listOf("A piano", "A keyboard", "A treasure map", "A padlock"),
            correctIndex = 1,
            hint = "You type on it with your fingers at a computer!",
            funFact = "The QWERTY keyboard layout was invented in the 1870s for mechanical typewriters."
        ),
        MultipleChoiceQuestion(
            id = "r04",
            type = ChallengeType.RIDDLE,
            category = "Nature Riddle",
            prompt = "I have cities, but no houses. I have mountains, but no trees. I have water, but no fish. What am I?",
            choices = listOf("A globe", "A map", "A postcard", "A compass"),
            correctIndex = 1,
            hint = "You can fold it up or zoom in on it to plan a road trip.",
            funFact = "People who draw and design maps are called cartographers."
        ),
        MultipleChoiceQuestion(
            id = "r05",
            type = ChallengeType.RIDDLE,
            category = "Clever Thinking",
            prompt = "What has to be broken before you can use it?",
            choices = listOf("A pencil", "An egg", "A piggy bank", "A glow stick"),
            correctIndex = 1,
            hint = "Crack it into a bowl to make pancakes or omelets!",
            funFact = "An ostrich egg is the biggest bird egg in the world—as heavy as about 24 chicken eggs."
        ),
        MultipleChoiceQuestion(
            id = "r06",
            type = ChallengeType.RIDDLE,
            category = "Classic Riddle",
            prompt = "I am tall when I am young, and I am short when I am old. What am I?",
            choices = listOf("A giraffe", "A tree", "A candle", "An icicle"),
            correctIndex = 2,
            hint = "You blow these out on a birthday cake!",
            funFact = "Beeswax candles burn hotter and brighter than regular paraffin candles."
        ),
        MultipleChoiceQuestion(
            id = "r07",
            type = ChallengeType.RIDDLE,
            category = "Word Play",
            prompt = "What has a neck, but no head?",
            choices = listOf("A turtle", "A bottle", "A scarf", "A snake"),
            correctIndex = 1,
            hint = "You pour water, milk, or juice out of it.",
            funFact = "Glass bottles can be recycled over and over again without losing quality."
        ),
        MultipleChoiceQuestion(
            id = "r08",
            type = ChallengeType.RIDDLE,
            category = "Classic Riddle",
            prompt = "What has one eye, but cannot see a single thing?",
            choices = listOf("A cyclops", "A potato", "A needle", "A pirate"),
            correctIndex = 2,
            hint = "You push thread right through its tiny eye to sew a button.",
            funFact = "The oldest sewing needles ever found were carved from animal bone over 50,000 years ago."
        ),
        MultipleChoiceQuestion(
            id = "r09",
            type = ChallengeType.RIDDLE,
            category = "Clever Thinking",
            prompt = "What goes up and never comes back down?",
            choices = listOf("A helium balloon", "A rocket", "Your age", "A kite"),
            correctIndex = 2,
            hint = "It goes up by one every year on your birthday!",
            funFact = "A year on Jupiter takes almost 12 Earth years, so you'd still be a toddler there."
        ),
        MultipleChoiceQuestion(
            id = "r10",
            type = ChallengeType.RIDDLE,
            category = "Classic Riddle",
            prompt = "What has many teeth, but cannot bite?",
            choices = listOf("A shark toy", "A comb", "A zipper", "A sawfish"),
            correctIndex = 1,
            hint = "You run it through your hair in the morning.",
            funFact = "Ancient Vikings carried decorative combs made from antlers everywhere they went."
        ),
        MultipleChoiceQuestion(
            id = "r11",
            type = ChallengeType.RIDDLE,
            category = "Nature Riddle",
            prompt = "What runs all around a backyard, yet never moves an inch?",
            choices = listOf("A garden hose", "A fence", "A sprinkler", "A sidewalk"),
            correctIndex = 1,
            hint = "It keeps pets safely inside the yard.",
            funFact = "The longest fence in the world is Australia's Dingo Fence—over 3,400 miles long!"
        ),
        MultipleChoiceQuestion(
            id = "r12",
            type = ChallengeType.RIDDLE,
            category = "Word Play",
            prompt = "What kind of band never plays a single note of music?",
            choices = listOf("A marching band", "A rubber band", "A rock band", "A jazz band"),
            correctIndex = 1,
            hint = "It stretches and snaps around a stack of cards or pencils.",
            funFact = "Natural rubber comes from milky sap called latex tapped from tropical rubber trees."
        ),
        MultipleChoiceQuestion(
            id = "r13",
            type = ChallengeType.RIDDLE,
            category = "Clever Thinking",
            prompt = "What is full of holes, yet still holds lots of water?",
            choices = listOf("A colander", "A sponge", "A watering can", "A fishnet"),
            correctIndex = 1,
            hint = "Squeeze it in the sink to wash dishes or wipe a spill!",
            funFact = "Real sea sponges are actually living animals that have no brains, hearts, or eyes."
        ),
        MultipleChoiceQuestion(
            id = "r14",
            type = ChallengeType.RIDDLE,
            category = "Classic Riddle",
            prompt = "What can travel all around the world while staying in the exact same corner?",
            choices = listOf("A suitcase", "A stamp", "A compass", "A postcard"),
            correctIndex = 1,
            hint = "Stick it in the top-right corner of an envelope before mailing a letter.",
            funFact = "The world's first adhesive postage stamp was Britain's 'Penny Black' in 1840."
        ),
        MultipleChoiceQuestion(
            id = "r15",
            type = ChallengeType.RIDDLE,
            category = "Word Play",
            prompt = "What has four wheels and flies?",
            choices = listOf("A monster truck", "A garbage truck", "A jet airplane", "A skateboard"),
            correctIndex = 1,
            hint = "Think of buzzing insects that love smelly trash!",
            funFact = "A big garbage truck can compact and carry more than 10 tons of trash in one trip."
        ),
        MultipleChoiceQuestion(
            id = "r16",
            type = ChallengeType.RIDDLE,
            category = "Classic Riddle",
            prompt = "What belongs to you, yet other people use it way more than you do?",
            choices = listOf("Your backpack", "Your name", "Your bike", "Your shoes"),
            correctIndex = 1,
            hint = "People say it whenever they want to get your attention!",
            funFact = "Dolphins actually whistle unique 'signature names' to call out to their friends."
        ),
        MultipleChoiceQuestion(
            id = "r17",
            type = ChallengeType.RIDDLE,
            category = "Nature Riddle",
            prompt = "I follow you all day in the sunshine, but disappear the moment it gets dark. What am I?",
            choices = listOf("A cloud", "Your shadow", "A reflection", "The wind"),
            correctIndex = 1,
            hint = "Look down at the sidewalk on a bright sunny afternoon!",
            funFact = "Your shadow is shortest at solar noon when the sun is highest in the sky."
        ),
        MultipleChoiceQuestion(
            id = "r18",
            type = ChallengeType.RIDDLE,
            category = "Word Play",
            prompt = "What building has the most stories?",
            choices = listOf("A skyscraper", "A library", "A castle", "A museum"),
            correctIndex = 1,
            hint = "Think of books on shelves instead of elevator floors!",
            funFact = "The Library of Congress in Washington, D.C. holds more than 170 million items."
        ),
        MultipleChoiceQuestion(
            id = "r19",
            type = ChallengeType.RIDDLE,
            category = "Clever Thinking",
            prompt = "What can you catch, but never throw?",
            choices = listOf("A baseball", "A cold", "A frisbee", "A boomerang"),
            correctIndex = 1,
            hint = "Grab tissues and chicken soup if you catch this!",
            funFact = "A single sneeze can send droplets flying at up to 100 miles per hour."
        ),
        MultipleChoiceQuestion(
            id = "r20",
            type = ChallengeType.RIDDLE,
            category = "Classic Riddle",
            prompt = "What has legs, but doesn't walk?",
            choices = listOf("A caterpillar", "A table", "A crab", "A frog"),
            correctIndex = 1,
            hint = "You sit around it to eat dinner or play board games.",
            funFact = "A three-legged stool never wobbles because any three points always form a flat plane."
        ),
        MultipleChoiceQuestion(
            id = "r21",
            type = ChallengeType.RIDDLE,
            category = "Word Play",
            prompt = "What kind of room has no doors or windows?",
            choices = listOf("A basement", "A mushroom", "A treehouse", "A submarine"),
            correctIndex = 1,
            hint = "It pops up in damp grass—and sometimes on pizza!",
            funFact = "Mushrooms aren't plants or animals; they belong to their own kingdom called fungi."
        ),
        MultipleChoiceQuestion(
            id = "r22",
            type = ChallengeType.RIDDLE,
            category = "Classic Riddle",
            prompt = "The more you take away from me, the bigger I get. What am I?",
            choices = listOf("A snowball", "A hole", "A balloon", "A tower"),
            correctIndex = 1,
            hint = "Grab a shovel at the beach and start digging!",
            funFact = "The deepest hole ever dug by humans is the Kola Superdeep Borehole—7.5 miles deep!"
        ),
        MultipleChoiceQuestion(
            id = "r23",
            type = ChallengeType.RIDDLE,
            category = "Nature Riddle",
            prompt = "What has a bed, but never sleeps, and a mouth, but never eats?",
            choices = listOf("A whale", "A river", "A volcano", "A cave"),
            correctIndex = 1,
            hint = "It flows all the way to the ocean!",
            funFact = "The Amazon River carries more fresh water than any other river on Earth."
        ),
        MultipleChoiceQuestion(
            id = "r24",
            type = ChallengeType.RIDDLE,
            category = "Word Play",
            prompt = "What has ears, yet cannot hear a single sound?",
            choices = listOf("A scarecrow", "A cornfield", "A teddy bear", "A seashell"),
            correctIndex = 1,
            hint = "Farmers harvest sweet yellow cobs from it in the summer.",
            funFact = "Almost every ear of corn has an even number of rows of kernels—usually 16!"
        ),
        MultipleChoiceQuestion(
            id = "r25",
            type = ChallengeType.RIDDLE,
            category = "Clever Thinking",
            prompt = "What goes through towns and over hills, yet never moves?",
            choices = listOf("A train", "A road", "A river", "A power line"),
            correctIndex = 1,
            hint = "Cars, buses, and bikes drive right on top of it.",
            funFact = "The Pan-American Highway stretches nearly 19,000 miles from Alaska to Argentina."
        ),
        MultipleChoiceQuestion(
            id = "r26",
            type = ChallengeType.RIDDLE,
            category = "Classic Riddle",
            prompt = "I am light as a feather, yet even the strongest superhero can't hold me for 5 minutes. What am I?",
            choices = listOf("A soap bubble", "Your breath", "A snowflake", "A cloud"),
            correctIndex = 1,
            hint = "Take a deep inhale before diving underwater!",
            funFact = "Cuvier's beaked whales hold the mammal record—they can hold their breath for over 3 hours!"
        ),
        MultipleChoiceQuestion(
            id = "r27",
            type = ChallengeType.RIDDLE,
            category = "Word Play",
            prompt = "What starts with the letter T, is filled with T, and ends with the letter T?",
            choices = listOf("A trumpet", "A teapot", "A tent", "A toaster"),
            correctIndex = 1,
            hint = "Say the letter 'T' out loud—it sounds like a warm drink!",
            funFact = "Tea is the second most-consumed drink on Earth after plain water."
        ),
        MultipleChoiceQuestion(
            id = "r28",
            type = ChallengeType.RIDDLE,
            category = "Clever Thinking",
            prompt = "What has 13 hearts, but no lungs, brain, or stomach?",
            choices = listOf("An octopus", "A deck of cards", "A Valentine box", "A comic book"),
            correctIndex = 1,
            hint = "Shuffle them to play Go Fish or Uno-style card games!",
            funFact = "A standard 52-card deck matches the 52 weeks in a year, with 4 suits for the 4 seasons."
        ),
        MultipleChoiceQuestion(
            id = "r29",
            type = ChallengeType.RIDDLE,
            category = "Classic Riddle",
            prompt = "What has a thumb and four fingers, but is not alive?",
            choices = listOf("A mannequin", "A glove", "A shadow puppet", "A robot arm"),
            correctIndex = 1,
            hint = "Slip it on to keep your hands warm in the snow or catch a baseball!",
            funFact = "Astronaut spacesuit gloves have built-in fingertip heaters so hands don't freeze in space."
        ),
        MultipleChoiceQuestion(
            id = "r30",
            type = ChallengeType.RIDDLE,
            category = "Nature Riddle",
            prompt = "I speak without a mouth and hear without ears. I come alive with the wind. What am I?",
            choices = listOf("A whistle", "An echo", "A chime", "Thunder"),
            correctIndex = 1,
            hint = "Shout 'HELLO!' inside a big canyon or empty gym!",
            funFact = "Bats and dolphins use echoes—called echolocation—to map the world in total darkness."
        ),
        MultipleChoiceQuestion(
            id = "r31",
            type = ChallengeType.RIDDLE,
            category = "Word Play",
            prompt = "What word is spelled incorrectly in every single dictionary?",
            choices = listOf("Rhythm", "Incorrectly", "Dictionary", "Awkward"),
            correctIndex = 1,
            hint = "Read the question again very carefully—it's a sneaky word trick!",
            funFact = "The English language adds around 1,000 new words to dictionaries every year."
        ),
        MultipleChoiceQuestion(
            id = "r32",
            type = ChallengeType.RIDDLE,
            category = "Clever Thinking",
            prompt = "What can fill an entire room, yet takes up zero space?",
            choices = listOf("Air", "Light", "Music", "Fog"),
            correctIndex = 1,
            hint = "Flip a switch on the wall and the whole room fills instantly!",
            funFact = "Light travels so fast it could circle the Earth seven and a half times in one second."
        ),
        MultipleChoiceQuestion(
            id = "r33",
            type = ChallengeType.RIDDLE,
            category = "Classic Riddle",
            prompt = "What has a ring, but no finger?",
            choices = listOf("Saturn", "A telephone", "A tree stump", "A boxing arena"),
            correctIndex = 1,
            hint = "Pick it up when someone calls you!",
            funFact = "Alexander Graham Bell made the first phone call in 1876—he called his assistant in the next room."
        ),
        MultipleChoiceQuestion(
            id = "r34",
            type = ChallengeType.RIDDLE,
            category = "Word Play",
            prompt = "What kind of coat is always best put on wet?",
            choices = listOf("A raincoat", "A coat of paint", "A winter coat", "A lab coat"),
            correctIndex = 1,
            hint = "You use a roller or brush to put it on a bedroom wall!",
            funFact = "Ancient cave painters made red and yellow paint from crushed rocks mixed with water."
        ),
        MultipleChoiceQuestion(
            id = "r35",
            type = ChallengeType.RIDDLE,
            category = "Clever Thinking",
            prompt = "If you drop me, I'm sure to crack, but if you smile at me, I always smile right back. What am I?",
            choices = listOf("A glass cup", "A mirror", "A phone screen", "A snow globe"),
            correctIndex = 1,
            hint = "You look into it while brushing your teeth!",
            funFact = "Most household mirrors are actually a tiny bit green because of trace iron in the glass."
        )
    )

    private val baseTrivia: List<MultipleChoiceQuestion> = listOf(
        MultipleChoiceQuestion(
            id = "t01",
            type = ChallengeType.TRIVIA,
            category = "Space",
            prompt = "Which planet in our solar system is famous for its giant, icy rings?",
            choices = listOf("Mars", "Saturn", "Mercury", "Venus"),
            correctIndex = 1,
            hint = "It's the sixth planet from the Sun and looks like a cosmic hula hoop!",
            funFact = "Saturn's rings are up to 175,000 miles wide, yet in some places they're thinner than a two-story house!"
        ),
        MultipleChoiceQuestion(
            id = "t02",
            type = ChallengeType.TRIVIA,
            category = "Animals",
            prompt = "How many hearts does an octopus have?",
            choices = listOf("1", "2", "3", "8"),
            correctIndex = 2,
            hint = "More than two, but way fewer than its eight arms!",
            funFact = "Two octopus hearts pump blood to its gills, and the third pumps blood to the rest of its body."
        ),
        MultipleChoiceQuestion(
            id = "t03",
            type = ChallengeType.TRIVIA,
            category = "Dinosaurs",
            prompt = "Which dinosaur's name means 'three-horned face'?",
            choices = listOf("Stegosaurus", "Triceratops", "Velociraptor", "Ankylosaurus"),
            correctIndex = 1,
            hint = "'Tri' means three—just like a tricycle has three wheels!",
            funFact = "A Triceratops skull alone could grow up to 8 feet long—bigger than a grown-up's bed!"
        ),
        MultipleChoiceQuestion(
            id = "t04",
            type = ChallengeType.TRIVIA,
            category = "Animals",
            prompt = "What is the fastest land animal in the world?",
            choices = listOf("Lion", "Cheetah", "Greyhound", "Kangaroo"),
            correctIndex = 1,
            hint = "It's a spotted big cat that can sprint faster than a car on the highway!",
            funFact = "A cheetah can accelerate from 0 to 60 miles per hour in about 3 seconds."
        ),
        MultipleChoiceQuestion(
            id = "t05",
            type = ChallengeType.TRIVIA,
            category = "Science",
            prompt = "What gas do plants breathe in from the air to make their own food?",
            choices = listOf("Oxygen", "Carbon dioxide", "Helium", "Nitrogen"),
            correctIndex = 1,
            hint = "Humans breathe it out, and plants happily soak it right up!",
            funFact = "Through photosynthesis, plants turn sunlight, water, and carbon dioxide into sugar and fresh oxygen."
        ),
        MultipleChoiceQuestion(
            id = "t06",
            type = ChallengeType.TRIVIA,
            category = "Geography",
            prompt = "Which ocean is the largest and deepest on Earth?",
            choices = listOf("Atlantic Ocean", "Indian Ocean", "Pacific Ocean", "Arctic Ocean"),
            correctIndex = 2,
            hint = "Its name means 'peaceful' and it stretches from California all the way to Japan.",
            funFact = "The Pacific Ocean is so huge that all of Earth's continents could fit inside it!"
        ),
        MultipleChoiceQuestion(
            id = "t07",
            type = ChallengeType.TRIVIA,
            category = "Space",
            prompt = "Which planet is known as the 'Red Planet'?",
            choices = listOf("Jupiter", "Mars", "Neptune", "Mercury"),
            correctIndex = 1,
            hint = "NASA rovers like Perseverance and Curiosity drive around on its rusty dust!",
            funFact = "Mars looks red because its soil is packed with iron oxide—basically the same stuff as rust."
        ),
        MultipleChoiceQuestion(
            id = "t08",
            type = ChallengeType.TRIVIA,
            category = "Animals",
            prompt = "Which mammal is the only one capable of true powered flight?",
            choices = listOf("Flying squirrel", "Bat", "Sugar glider", "Penguin"),
            correctIndex = 1,
            hint = "It hangs upside down in caves and comes out at dusk to munch mosquitoes.",
            funFact = "A single little brown bat can eat up to 1,000 mosquito-sized insects in just one hour!"
        ),
        MultipleChoiceQuestion(
            id = "t09",
            type = ChallengeType.TRIVIA,
            category = "Science",
            prompt = "At what temperature does water freeze on the Fahrenheit scale?",
            choices = listOf("0°F", "32°F", "50°F", "100°F"),
            correctIndex = 1,
            hint = "It's 0° in Celsius, and a bit above 30 in Fahrenheit!",
            funFact = "Water is unusual because ice is less dense than liquid water—that's why ice cubes float."
        ),
        MultipleChoiceQuestion(
            id = "t10",
            type = ChallengeType.TRIVIA,
            category = "Dinosaurs",
            prompt = "Which armored dinosaur had a giant bony club at the end of its tail?",
            choices = listOf("Ankylosaurus", "Brachiosaurus", "Spinosaurus", "Pteranodon"),
            correctIndex = 0,
            hint = "It was built like a walking tank with armor plates across its back!",
            funFact = "Ankylosaurus even had bony armor protecting its eyelids."
        ),
        MultipleChoiceQuestion(
            id = "t11",
            type = ChallengeType.TRIVIA,
            category = "Human Body",
            prompt = "How many bones are in a grown-up human skeleton?",
            choices = listOf("106", "206", "306", "506"),
            correctIndex = 1,
            hint = "Just over two hundred!",
            funFact = "Babies are actually born with around 300 bones—many fuse together as you grow taller."
        ),
        MultipleChoiceQuestion(
            id = "t12",
            type = ChallengeType.TRIVIA,
            category = "Geography",
            prompt = "Which continent is home to penguins, glaciers, and zero permanent cities?",
            choices = listOf("Australia", "Antarctica", "Europe", "South America"),
            correctIndex = 1,
            hint = "It sits right at the very bottom of the globe at the South Pole.",
            funFact = "Antarctica holds about 70% of all the fresh water on Earth—frozen in giant ice sheets!"
        ),
        MultipleChoiceQuestion(
            id = "t13",
            type = ChallengeType.TRIVIA,
            category = "Animals",
            prompt = "What is the largest animal to have ever lived on Earth?",
            choices = listOf("T-Rex", "African Elephant", "Blue Whale", "Giant Squid"),
            correctIndex = 2,
            hint = "It swims in the ocean and is even bigger than any dinosaur!",
            funFact = "A blue whale's tongue alone can weigh as much as a full-grown elephant."
        ),
        MultipleChoiceQuestion(
            id = "t14",
            type = ChallengeType.TRIVIA,
            category = "Space",
            prompt = "What is the biggest planet in our solar system?",
            choices = listOf("Saturn", "Jupiter", "Uranus", "Earth"),
            correctIndex = 1,
            hint = "It's a giant gas planet with a swirling storm called the Great Red Spot!",
            funFact = "More than 1,300 Earths could fit inside Jupiter."
        ),
        MultipleChoiceQuestion(
            id = "t15",
            type = ChallengeType.TRIVIA,
            category = "Science",
            prompt = "What do you call molten rock AFTER it erupts out of a volcano?",
            choices = listOf("Magma", "Lava", "Granite", "Ash"),
            correctIndex = 1,
            hint = "Underground it's magma; once it flows outside, it has a 4-letter name!",
            funFact = "Fresh lava can glow bright orange at temperatures over 2,000°F."
        ),
        MultipleChoiceQuestion(
            id = "t16",
            type = ChallengeType.TRIVIA,
            category = "Animals",
            prompt = "A group of lions is called a...",
            choices = listOf("Pack", "Pride", "Herd", "Flock"),
            correctIndex = 1,
            hint = "It's also a word for feeling super proud of yourself!",
            funFact = "A lion's roar is so loud it can be heard up to 5 miles away."
        ),
        MultipleChoiceQuestion(
            id = "t17",
            type = ChallengeType.TRIVIA,
            category = "Inventions",
            prompt = "Who built and flew the first powered airplane in 1903 at Kitty Hawk?",
            choices = listOf("Thomas Edison", "The Wright Brothers", "Nikola Tesla", "Benjamin Franklin"),
            correctIndex = 1,
            hint = "Two brothers who started out running a bicycle shop in Ohio!",
            funFact = "Their very first flight lasted 12 seconds and covered 120 feet—shorter than a modern jet's wing!"
        ),
        MultipleChoiceQuestion(
            id = "t18",
            type = ChallengeType.TRIVIA,
            category = "Geography",
            prompt = "Which country is famous for pyramids, pharaohs, and the Nile River?",
            choices = listOf("Greece", "Egypt", "Mexico", "Peru"),
            correctIndex = 1,
            hint = "It's in northeast Africa and home to the Great Sphinx!",
            funFact = "The Great Pyramid of Giza was the tallest human-made structure on Earth for over 3,800 years."
        ),
        MultipleChoiceQuestion(
            id = "t19",
            type = ChallengeType.TRIVIA,
            category = "Science",
            prompt = "Which metal is liquid at room temperature?",
            choices = listOf("Iron", "Copper", "Mercury", "Gold"),
            correctIndex = 2,
            hint = "It shares its name with the planet closest to the Sun!",
            funFact = "Mercury was once called 'quicksilver' because its shiny silver droplets roll around so fast."
        ),
        MultipleChoiceQuestion(
            id = "t20",
            type = ChallengeType.TRIVIA,
            category = "Animals",
            prompt = "What color is a polar bear's skin underneath all that white fur?",
            choices = listOf("Pink", "White", "Black", "Gray"),
            correctIndex = 2,
            hint = "A dark color helps soak up warmth from the Arctic sun!",
            funFact = "Polar bear fur isn't actually white either—each hair is clear and hollow, scattering light!"
        ),
        MultipleChoiceQuestion(
            id = "t21",
            type = ChallengeType.TRIVIA,
            category = "Space",
            prompt = "How long does it take Earth to travel all the way around the Sun once?",
            choices = listOf("24 hours", "30 days", "365 days", "100 days"),
            correctIndex = 2,
            hint = "That's one full year on the calendar!",
            funFact = "Earth zooms around the Sun at about 67,000 miles per hour!"
        ),
        MultipleChoiceQuestion(
            id = "t22",
            type = ChallengeType.TRIVIA,
            category = "Nature",
            prompt = "How many legs does every insect have?",
            choices = listOf("4", "6", "8", "10"),
            correctIndex = 1,
            hint = "Spiders have 8—insects have two fewer!",
            funFact = "Scientists have discovered over 1 million insect species, and millions more may still be unnamed."
        ),
        MultipleChoiceQuestion(
            id = "t23",
            type = ChallengeType.TRIVIA,
            category = "Sports",
            prompt = "In basketball, how many points is a shot made from behind the big arc?",
            choices = listOf("1 point", "2 points", "3 points", "4 points"),
            correctIndex = 2,
            hint = "Swish it from downtown for this many points!",
            funFact = "The very first basketball games in 1891 used real peach baskets—someone had to climb a ladder to get the ball!"
        ),
        MultipleChoiceQuestion(
            id = "t24",
            type = ChallengeType.TRIVIA,
            category = "Science",
            prompt = "Which part of a plant drinks up water and nutrients from the soil?",
            choices = listOf("Leaves", "Petals", "Roots", "Seeds"),
            correctIndex = 2,
            hint = "They grow underground and anchor the plant in place.",
            funFact = "A single giant oak tree can drink over 50 gallons of water on a hot summer day."
        ),
        MultipleChoiceQuestion(
            id = "t25",
            type = ChallengeType.TRIVIA,
            category = "Animals",
            prompt = "Which bird is famous for being able to fly backward?",
            choices = listOf("Eagle", "Hummingbird", "Owl", "Flamingo"),
            correctIndex = 1,
            hint = "It's tiny, sips flower nectar, and its wings beat so fast they hum!",
            funFact = "A hummingbird's wings can flap up to 80 times per second."
        ),
        MultipleChoiceQuestion(
            id = "t26",
            type = ChallengeType.TRIVIA,
            category = "Geography",
            prompt = "What is the tallest mountain on Earth above sea level?",
            choices = listOf("Mount Kilimanjaro", "Mount Everest", "Mount Fuji", "Denali"),
            correctIndex = 1,
            hint = "It towers in the Himalayas between Nepal and Tibet.",
            funFact = "Mount Everest is 29,031 feet tall—and still grows a tiny fraction of an inch every year!"
        ),
        MultipleChoiceQuestion(
            id = "t27",
            type = ChallengeType.TRIVIA,
            category = "Human Body",
            prompt = "Which organ pumps blood to every part of your body?",
            choices = listOf("Lungs", "Stomach", "Heart", "Brain"),
            correctIndex = 2,
            hint = "Put your hand on your chest after running and feel it thumping!",
            funFact = "Your heart beats around 100,000 times every single day."
        ),
        MultipleChoiceQuestion(
            id = "t28",
            type = ChallengeType.TRIVIA,
            category = "Space",
            prompt = "Who was the first person to walk on the Moon in 1969?",
            choices = listOf("Buzz Aldrin", "Neil Armstrong", "Sally Ride", "Yuri Gagarin"),
            correctIndex = 1,
            hint = "He said, 'That's one small step for man, one giant leap for mankind.'",
            funFact = "Because there is no wind on the Moon, astronaut footprints from 1969 are still there today!"
        ),
        MultipleChoiceQuestion(
            id = "t29",
            type = ChallengeType.TRIVIA,
            category = "Animals",
            prompt = "Which sea creature can regrow an entire lost arm?",
            choices = listOf("Dolphin", "Sea star", "Clownfish", "Sea turtle"),
            correctIndex = 1,
            hint = "It's shaped like a five-pointed star and clings to tidepool rocks!",
            funFact = "Some sea stars can even regrow a whole new body from a single arm."
        ),
        MultipleChoiceQuestion(
            id = "t30",
            type = ChallengeType.TRIVIA,
            category = "Science",
            prompt = "What force pulls everything toward the center of the Earth?",
            choices = listOf("Magnetism", "Friction", "Gravity", "Electricity"),
            correctIndex = 2,
            hint = "It's why a dropped ball falls down instead of floating away!",
            funFact = "On the Moon, gravity is one-sixth as strong as Earth's, so you could jump six times higher!"
        ),
        MultipleChoiceQuestion(
            id = "t31",
            type = ChallengeType.TRIVIA,
            category = "Dinosaurs",
            prompt = "What does the word 'dinosaur' mean in ancient Greek?",
            choices = listOf("Giant dragon", "Terrible lizard", "Thunder beast", "Ancient bird"),
            correctIndex = 1,
            hint = "British scientist Richard Owen coined the name in 1842.",
            funFact = "Birds are actually living descendants of small feathered theropod dinosaurs!"
        ),
        MultipleChoiceQuestion(
            id = "t32",
            type = ChallengeType.TRIVIA,
            category = "Geography",
            prompt = "How many continents are there on Earth?",
            choices = listOf("5", "6", "7", "8"),
            correctIndex = 2,
            hint = "North & South America, Europe, Asia, Africa, Australia, and Antarctica!",
            funFact = "Asia is the largest continent and holds more than half of all people on Earth."
        ),
        MultipleChoiceQuestion(
            id = "t33",
            type = ChallengeType.TRIVIA,
            category = "Animals",
            prompt = "Which animal has the longest neck in the world?",
            choices = listOf("Ostrich", "Giraffe", "Camel", "Llama"),
            correctIndex = 1,
            hint = "It munch-munches leaves right off the tops of African acacia trees!",
            funFact = "Even though a giraffe's neck is 6 feet long, it has the exact same number of neck bones as a human—7!"
        ),
        MultipleChoiceQuestion(
            id = "t34",
            type = ChallengeType.TRIVIA,
            category = "Science",
            prompt = "What are the three primary colors of paint?",
            choices = listOf("Red, Yellow, Blue", "Green, Orange, Purple", "Red, Green, White", "Blue, Black, Yellow"),
            correctIndex = 0,
            hint = "Mix them together to make orange, green, and purple!",
            funFact = "Your TV screen mixes light differently—every pixel uses tiny Red, Green, and Blue lights!"
        ),
        MultipleChoiceQuestion(
            id = "t35",
            type = ChallengeType.TRIVIA,
            category = "Nature",
            prompt = "What do bees collect from flowers to make honey?",
            choices = listOf("Dewdrops", "Nectar", "Sap", "Seeds"),
            correctIndex = 1,
            hint = "It's a sweet sugary liquid tucked inside flower blossoms!",
            funFact = "Honey never spoils—archaeologists found 3,000-year-old honey in Egyptian tombs that was still edible!"
        )
    )
}
